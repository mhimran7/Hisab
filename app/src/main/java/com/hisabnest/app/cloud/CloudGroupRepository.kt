package com.hisabnest.app.cloud

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow

/** One cloud group: sharedGroups/{groupId} in Firestore. */
data class CloudGroup(
    val id: String,
    val name: String,
    val ownerUid: String,
    val inviteCode: String,
    val memberUids: List<String>,
    val memberNames: Map<String, String>,
    val createdAt: Long
) {
    fun memberName(uid: String): String =
        memberNames[uid]?.takeIf { it.isNotBlank() } ?: uid.take(8)

    /** Invite code grouped for reading aloud, e.g. ABCD-EFGH. */
    val inviteCodeDisplay: String
        get() = if (inviteCode.length == 8) {
            inviteCode.substring(0, 4) + "-" + inviteCode.substring(4)
        } else {
            inviteCode
        }
}

/** One shared expense: sharedGroups/{groupId}/expenses/{id}. */
data class CloudGroupExpense(
    val id: String,
    val title: String,
    val amountMinor: Long,
    val currency: String,
    val paidByUid: String,
    val paidByName: String,
    val splitMemberUids: List<String>,
    val createdAt: Long
)

enum class CloudGroupStatus { NOT_CONFIGURED, SIGNED_OUT, SIGNED_IN }

data class CloudGroupSession(
    val status: CloudGroupStatus,
    val uid: String = "",
    val displayName: String = "",
    val email: String = ""
)

enum class CloudGroupError {
    NOT_CONFIGURED, NOT_SIGNED_IN, INVALID_INPUT, CODE_NOT_FOUND,
    PERMISSION_DENIED, OFFLINE, UNKNOWN,

    /** Group/expense details the rules would reject (name, amount). */
    INVALID_DETAILS
}

class CloudGroupException(val kind: CloudGroupError) :
    Exception(kind.name)

/**
 * Cloud group invites via Firestore (kit 5.15 cloud part).
 *
 * Layout:
 *   sharedGroups/{groupId}            ownerUid, name, inviteCode,
 *                                     memberUids, memberNames,
 *                                     createdAt
 *   sharedGroups/{groupId}/expenses/{id}
 *                                     title, amountMinor, currency,
 *                                     paidByUid, paidByName,
 *                                     splitMemberUids, createdAt
 *   inviteCodes/{code}                groupId, ownerUid, createdAt
 *
 * Joining uses the inviteCodes document (get by exact code, never
 * listable) instead of querying sharedGroups by inviteCode: a list
 * rule permissive enough for that query would also let any signed-in
 * user enumerate every group and harvest invite codes. The code is
 * the secret; knowing it reveals only the random group id, and the
 * rules then allow an update that adds only the joining user.
 * See firestore.rules.
 *
 * Every entry point is guarded by [FirebaseAvailability] and a
 * signed-in check, so guest builds without google-services.json
 * simply report NOT_CONFIGURED and local groups keep working.
 */
@Singleton
class CloudGroupRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    val isConfigured: Boolean get() = FirebaseAvailability.isReady(context)

    fun session(): CloudGroupSession {
        if (!isConfigured) {
            return CloudGroupSession(CloudGroupStatus.NOT_CONFIGURED)
        }
        val user = runCatching { FirebaseAuth.getInstance().currentUser }
            .getOrNull()
            ?: return CloudGroupSession(CloudGroupStatus.SIGNED_OUT)
        return CloudGroupSession(
            status = CloudGroupStatus.SIGNED_IN,
            uid = user.uid,
            displayName = user.displayName.orEmpty(),
            email = user.email.orEmpty()
        )
    }

    private fun requireSession(): CloudGroupSession {
        val session = session()
        when (session.status) {
            CloudGroupStatus.NOT_CONFIGURED ->
                throw CloudGroupException(CloudGroupError.NOT_CONFIGURED)
            CloudGroupStatus.SIGNED_OUT ->
                throw CloudGroupException(CloudGroupError.NOT_SIGNED_IN)
            CloudGroupStatus.SIGNED_IN -> Unit
        }
        return session
    }

    private fun db(): FirebaseFirestore = FirebaseFirestore.getInstance()

    private fun displayName(session: CloudGroupSession, fallback: String): String =
        // firestore.rules cap memberNames / paidByName at 80 chars;
        // a longer Google/profile name must be trimmed here or the
        // join/expense write is rejected as PERMISSION_DENIED.
        (session.displayName.takeIf { it.isNotBlank() }
            ?: fallback.takeIf { it.isNotBlank() }
            ?: session.email.substringBefore("@")
                .takeIf { it.isNotBlank() }
            ?: "Member").trim().take(80)

    /**
     * Firestore write tasks only complete on server ack, so a write
     * started with no network hangs the busy spinner indefinitely
     * (and then silently applies later). Fail fast as OFFLINE
     * instead; reads/listeners still serve the local cache.
     */
    private fun requireOnline() {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        val network = manager?.activeNetwork
        val capabilities = if (manager != null && network != null) {
            manager.getNetworkCapabilities(network)
        } else {
            null
        }
        val online = capabilities?.hasCapability(
            NetworkCapabilities.NET_CAPABILITY_INTERNET
        ) == true
        if (!online) {
            throw CloudGroupException(CloudGroupError.OFFLINE)
        }
    }

    // ------------------------------------------------------------- groups

    /**
     * Creates a group plus its invite-code document in one batch.
     * Retries with a fresh code if the generated code is taken
     * (the rules refuse to overwrite an existing inviteCodes doc,
     * so a collision can never hijack another group).
     */
    suspend fun createGroup(
        name: String,
        fallbackName: String
    ): CloudGroup {
        val session = requireSession()
        requireOnline()
        val cleanName = name.trim()
        if (cleanName.isEmpty() || cleanName.length > 80) {
            throw CloudGroupException(CloudGroupError.INVALID_DETAILS)
        }
        val myName = displayName(session, fallbackName)
        var lastError: Exception? = null
        repeat(MAX_CODE_ATTEMPTS) {
            val code = generateInviteCode()
            try {
                val inviteRef = db().collection(INVITE_CODES).document(code)
                if (inviteRef.get().awaitTask().exists()) return@repeat
                val groupRef = db().collection(SHARED_GROUPS).document()
                val now = System.currentTimeMillis()
                val group = CloudGroup(
                    id = groupRef.id,
                    name = cleanName,
                    ownerUid = session.uid,
                    inviteCode = code,
                    memberUids = listOf(session.uid),
                    memberNames = mapOf(session.uid to myName),
                    createdAt = now
                )
                val batch = db().batch()
                batch.set(
                    groupRef,
                    mapOf(
                        "ownerUid" to group.ownerUid,
                        "name" to group.name,
                        "inviteCode" to group.inviteCode,
                        "memberUids" to group.memberUids,
                        "memberNames" to group.memberNames,
                        "createdAt" to group.createdAt
                    )
                )
                batch.set(
                    inviteRef,
                    mapOf(
                        "groupId" to group.id,
                        "ownerUid" to session.uid,
                        "createdAt" to now
                    )
                )
                batch.commit().awaitTask()
                return group
            } catch (error: Exception) {
                lastError = error
                // A permission error after the existence check usually
                // means someone claimed this code in between; retry
                // with a new code. If the code is still free, the
                // rules are not published, so stop and report that.
                val denied = error is FirebaseFirestoreException &&
                    error.code ==
                    FirebaseFirestoreException.Code.PERMISSION_DENIED
                if (denied) {
                    val taken = runCatching {
                        db().collection(INVITE_CODES).document(code)
                            .get().awaitTask().exists()
                    }.getOrDefault(false)
                    if (!taken) throw mapError(error)
                } else {
                    throw mapError(error)
                }
            }
        }
        throw mapError(lastError ?: IllegalStateException("No invite code"))
    }

    /**
     * Joins the group behind [rawCode]. Returns the group and whether
     * the user was already a member. The rules allow only an update
     * that appends the joining user's own uid (and their name).
     */
    suspend fun joinByCode(
        rawCode: String,
        fallbackName: String
    ): Pair<CloudGroup, Boolean> {
        val session = requireSession()
        requireOnline()
        val code = normalizeCode(rawCode)
        if (code.length != CODE_LENGTH) {
            throw CloudGroupException(CloudGroupError.INVALID_INPUT)
        }
        try {
            val invite = db().collection(INVITE_CODES).document(code)
                .get().awaitTask()
            val groupId = invite.getString("groupId")
            if (!invite.exists() || groupId.isNullOrBlank()) {
                throw CloudGroupException(CloudGroupError.CODE_NOT_FOUND)
            }
            val groupRef = db().collection(SHARED_GROUPS).document(groupId)
            // Already a member? The get succeeds only for members.
            val existing = runCatching { groupRef.get().awaitTask() }
                .getOrNull()
            if (existing != null && existing.exists()) {
                return parseGroup(existing) to true
            }
            groupRef.update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(session.uid),
                    "memberNames.${session.uid}" to
                        displayName(session, fallbackName)
                )
            ).awaitTask()
            val joined = groupRef.get().awaitTask()
            if (!joined.exists()) {
                throw CloudGroupException(CloudGroupError.CODE_NOT_FOUND)
            }
            return parseGroup(joined) to false
        } catch (error: CloudGroupException) {
            throw error
        } catch (error: Exception) {
            throw mapError(error)
        }
    }

    /** Live list of the groups the signed-in user belongs to. */
    fun myGroups(): Flow<List<CloudGroup>> = callbackFlow {
        val session = requireSession()
        val registration = db().collection(SHARED_GROUPS)
            .whereArrayContains("memberUids", session.uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(mapError(error))
                    return@addSnapshotListener
                }
                val groups = snapshot?.documents
                    ?.mapNotNull { runCatching { parseGroup(it) }.getOrNull() }
                    ?.sortedByDescending { it.createdAt }
                    .orEmpty()
                trySend(groups)
            }
        awaitClose { registration.remove() }
    }.buffer(Channel.UNLIMITED)

    suspend fun group(groupId: String): CloudGroup {
        requireSession()
        try {
            val doc = db().collection(SHARED_GROUPS).document(groupId)
                .get().awaitTask()
            if (!doc.exists()) {
                throw CloudGroupException(CloudGroupError.CODE_NOT_FOUND)
            }
            return parseGroup(doc)
        } catch (error: CloudGroupException) {
            throw error
        } catch (error: Exception) {
            throw mapError(error)
        }
    }

    // ----------------------------------------------------------- expenses

    /** Live expenses of one group, newest first. */
    fun expenses(groupId: String): Flow<List<CloudGroupExpense>> =
        callbackFlow {
            requireSession()
            val registration = db().collection(SHARED_GROUPS)
                .document(groupId).collection(EXPENSES)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        close(mapError(error))
                        return@addSnapshotListener
                    }
                    val expenses = snapshot?.documents
                        ?.mapNotNull {
                            runCatching { parseExpense(it) }.getOrNull()
                        }
                        .orEmpty()
                    trySend(expenses)
                }
            awaitClose { registration.remove() }
        }.buffer(Channel.UNLIMITED)

    suspend fun addExpense(
        groupId: String,
        title: String,
        amountMinor: Long,
        currency: String,
        splitMemberUids: List<String>,
        fallbackName: String
    ): CloudGroupExpense {
        val session = requireSession()
        requireOnline()
        val cleanTitle = title.trim()
        val split = splitMemberUids.distinct()
        // Bounds mirror firestore.rules exactly, so a too-large
        // amount is reported as invalid details here instead of
        // surfacing as a misleading PERMISSION_DENIED.
        if (cleanTitle.isEmpty() || cleanTitle.length > 120 ||
            amountMinor <= 0L || amountMinor >= 1_000_000_000_000L ||
            split.isEmpty() || split.size > 50 ||
            currency.length != 3
        ) {
            throw CloudGroupException(CloudGroupError.INVALID_DETAILS)
        }
        val expense = CloudGroupExpense(
            id = "",
            title = cleanTitle,
            amountMinor = amountMinor,
            currency = currency.uppercase(),
            paidByUid = session.uid,
            paidByName = displayName(session, fallbackName),
            splitMemberUids = split,
            createdAt = System.currentTimeMillis()
        )
        try {
            val ref = db().collection(SHARED_GROUPS).document(groupId)
                .collection(EXPENSES).document()
            ref.set(
                mapOf(
                    "title" to expense.title,
                    "amountMinor" to expense.amountMinor,
                    "currency" to expense.currency,
                    "paidByUid" to expense.paidByUid,
                    "paidByName" to expense.paidByName,
                    "splitMemberUids" to expense.splitMemberUids,
                    "createdAt" to expense.createdAt
                )
            ).awaitTask()
            return expense.copy(id = ref.id)
        } catch (error: Exception) {
            throw mapError(error)
        }
    }

    /** Deletes an expense; the rules allow only the payer's own. */
    suspend fun deleteExpense(groupId: String, expenseId: String) {
        requireSession()
        requireOnline()
        try {
            db().collection(SHARED_GROUPS).document(groupId)
                .collection(EXPENSES).document(expenseId)
                .delete().awaitTask()
        } catch (error: Exception) {
            throw mapError(error)
        }
    }

    // -------------------------------------------------------------- misc

    private fun parseGroup(doc: DocumentSnapshot): CloudGroup {
        val memberUids = (doc.get("memberUids") as? List<*>)
            ?.filterIsInstance<String>().orEmpty()
        val memberNames = (doc.get("memberNames") as? Map<*, *>)
            ?.entries
            ?.mapNotNull { (key, value) ->
                val uid = key as? String ?: return@mapNotNull null
                val name = value as? String ?: return@mapNotNull null
                uid to name
            }
            ?.toMap().orEmpty()
        return CloudGroup(
            id = doc.id,
            name = doc.getString("name").orEmpty(),
            ownerUid = doc.getString("ownerUid").orEmpty(),
            inviteCode = doc.getString("inviteCode").orEmpty(),
            memberUids = memberUids,
            memberNames = memberNames,
            createdAt = doc.getLong("createdAt") ?: 0L
        )
    }

    private fun parseExpense(doc: DocumentSnapshot): CloudGroupExpense =
        CloudGroupExpense(
            id = doc.id,
            title = doc.getString("title").orEmpty(),
            amountMinor = doc.getLong("amountMinor") ?: 0L,
            currency = doc.getString("currency") ?: "BDT",
            paidByUid = doc.getString("paidByUid").orEmpty(),
            paidByName = doc.getString("paidByName").orEmpty(),
            splitMemberUids = (doc.get("splitMemberUids") as? List<*>)
                ?.filterIsInstance<String>().orEmpty(),
            createdAt = doc.getLong("createdAt") ?: 0L
        )

    private fun mapError(error: Throwable): CloudGroupException {
        // Cancellation is not a cloud failure: never convert it
        // into an error the UI then reports (or a create retry).
        if (error is CancellationException) throw error
        if (error is CloudGroupException) return error
        val kind = if (error is FirebaseFirestoreException) {
            when (error.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    CloudGroupError.PERMISSION_DENIED
                FirebaseFirestoreException.Code.UNAVAILABLE,
                FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                    CloudGroupError.OFFLINE
                FirebaseFirestoreException.Code.NOT_FOUND ->
                    CloudGroupError.CODE_NOT_FOUND
                FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                    CloudGroupError.NOT_SIGNED_IN
                else -> CloudGroupError.UNKNOWN
            }
        } else {
            CloudGroupError.UNKNOWN
        }
        return CloudGroupException(kind)
    }

    companion object {
        const val SHARED_GROUPS = "sharedGroups"
        const val INVITE_CODES = "inviteCodes"
        const val EXPENSES = "expenses"
        const val CODE_LENGTH = 8
        private const val MAX_CODE_ATTEMPTS = 6

        // No 0/O/1/I/L so codes survive being read aloud or typed.
        private const val CODE_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
        private val random = SecureRandom()

        fun generateInviteCode(): String = buildString(CODE_LENGTH) {
            repeat(CODE_LENGTH) {
                append(CODE_ALPHABET[random.nextInt(CODE_ALPHABET.length)])
            }
        }

        /**
         * Accepts "abcd-efgh", "ABCD EFGH", or the whole shared
         * invite message pasted in (the code is extracted from
         * it). A bare typed code keeps the old lenient filtering
         * so a mistyped look-alike letter still reaches the
         * CODE_NOT_FOUND path instead of a format error.
         */
        fun normalizeCode(raw: String): String {
            val upper = raw.uppercase()
            val filtered = upper.filter { it.isLetterOrDigit() }
            if (filtered.length == CODE_LENGTH) return filtered
            val hyphenated = Regex(
                "[$CODE_ALPHABET]{4}-[$CODE_ALPHABET]{4}"
            ).find(upper)?.value
            if (hyphenated != null) {
                return hyphenated.filter { it.isLetterOrDigit() }
            }
            return Regex("\\b[$CODE_ALPHABET]{8}\\b")
                .find(upper)?.value ?: filtered
        }
    }
}
