package com.hisabnest.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** M8 sync merge / first-sync / remote-config / auth-error tests. */
class SyncMergeTest {

    private fun row(
        id: String,
        updatedAt: Long,
        deleted: Boolean = false,
        rev: Int = 1,
        name: String = "Cash"
    ) = SyncRow(
        table = "wallets",
        id = id,
        updatedAt = updatedAt,
        deleted = deleted,
        rev = rev,
        fields = mapOf(
            "id" to id,
            "name" to name,
            "updatedAt" to updatedAt,
            "deletedAt" to if (deleted) updatedAt else null,
            "rev" to rev,
            "syncState" to 0
        )
    )

    @Test
    fun localOnlyPushesAndCloudOnlyApplies() {
        val result = SyncMerge.merge(
            local = listOf(row("a", 100)),
            cloud = listOf(row("b", 100)),
            lastSyncAt = 0,
            now = 1000
        )
        assertEquals(listOf("a"), result.toPush.map { it.id })
        assertEquals(listOf("b"), result.toApply.map { it.id })
        assertTrue(result.conflicts.isEmpty())
    }

    @Test
    fun identicalRowsDoNothing() {
        val result = SyncMerge.merge(
            local = listOf(row("a", 100)),
            cloud = listOf(row("a", 200)), // bookkeeping differs only
            lastSyncAt = 50,
            now = 1000
        )
        assertTrue(result.toPush.isEmpty())
        assertTrue(result.toApply.isEmpty())
    }

    @Test
    fun lastWriteWinsBothWays() {
        val localNewer = SyncMerge.merge(
            local = listOf(row("a", 300, name = "Mine")),
            cloud = listOf(row("a", 200, name = "Cloud")),
            lastSyncAt = 250,
            now = 1000
        )
        assertEquals(1, localNewer.toPush.size)
        assertTrue(localNewer.toApply.isEmpty())

        val cloudNewer = SyncMerge.merge(
            local = listOf(row("a", 200, name = "Mine")),
            cloud = listOf(row("a", 300, name = "Cloud")),
            lastSyncAt = 250,
            now = 1000
        )
        assertEquals(1, cloudNewer.toApply.size)
        assertTrue(cloudNewer.toPush.isEmpty())
    }

    @Test
    fun bothChangedSinceLastSyncIsAConflict() {
        val result = SyncMerge.merge(
            local = listOf(row("a", 300, name = "Mine")),
            cloud = listOf(row("a", 400, name = "Cloud")),
            lastSyncAt = 100,
            now = 1000
        )
        assertEquals(1, result.conflicts.size)
        assertFalse(result.conflicts.single().localWon)
        // LWW winner still applied so sync never blocks.
        assertEquals(1, result.toApply.size)
    }

    @Test
    fun tieBreaksRevThenTombstoneThenCloud() {
        assertTrue(
            SyncMerge.localWins(
                row("a", 100, rev = 3), row("a", 100, rev = 2)
            )
        )
        assertTrue(
            SyncMerge.localWins(
                row("a", 100, deleted = true), row("a", 100)
            )
        )
        assertFalse(
            SyncMerge.localWins(row("a", 100), row("a", 100))
        )
    }

    @Test
    fun locallyDeletedRowPushesTombstoneNotResurrection() {
        // Row existed in cloud at last sync (updatedAt 50 <= 100),
        // missing locally now: this phone deleted it.
        val result = SyncMerge.merge(
            local = emptyList(),
            cloud = listOf(row("a", 50)),
            lastSyncAt = 100,
            now = 1000
        )
        assertEquals(1, result.toPush.size)
        assertTrue(result.toPush.single().deleted)
        assertEquals(1000L, result.toPush.single().updatedAt)
        assertTrue(result.toApply.isEmpty())
    }

    @Test
    fun cloudTombstoneAppliesLocally() {
        val result = SyncMerge.merge(
            local = listOf(row("a", 100)),
            cloud = listOf(row("a", 500, deleted = true)),
            lastSyncAt = 200,
            now = 1000
        )
        assertEquals(1, result.toApply.size)
        assertTrue(result.toApply.single().deleted)
    }

    @Test
    fun cloudTombstoneForUnknownRowIsIgnored() {
        val result = SyncMerge.merge(
            local = emptyList(),
            cloud = listOf(row("a", 500, deleted = true)),
            lastSyncAt = 100,
            now = 1000
        )
        assertTrue(result.toPush.isEmpty())
        assertTrue(result.toApply.isEmpty())
    }

    @Test
    fun firstSyncNeedsChoiceOnlyWhenBothSidesHaveData() {
        assertTrue(
            FirstSyncPolicy.needsChoice(10, 5, 0, "", "uid1")
        )
        assertTrue(
            FirstSyncPolicy.needsChoice(10, 5, 999, "other", "uid1")
        )
        assertFalse(
            FirstSyncPolicy.needsChoice(10, 5, 999, "uid1", "uid1")
        )
        assertFalse(FirstSyncPolicy.needsChoice(0, 5, 0, "", "uid1"))
        assertFalse(FirstSyncPolicy.needsChoice(10, 0, 0, "", "uid1"))
        assertEquals(
            FirstSyncChoice.UPLOAD_LOCAL,
            FirstSyncPolicy.automaticChoice(10, 0)
        )
        assertEquals(
            FirstSyncChoice.DOWNLOAD_CLOUD,
            FirstSyncPolicy.automaticChoice(0, 10)
        )
        assertEquals(
            FirstSyncChoice.MERGE,
            FirstSyncPolicy.automaticChoice(10, 10)
        )
    }

    @Test
    fun remoteConfigDefaultsAndParsing() {
        val defaults = RemoteValues.fromMap(emptyMap())
        assertEquals(3, defaults.maxWalletsFree)
        assertEquals(5, defaults.maxCustomCategoriesFree)
        assertFalse(defaults.groupSharingEnabled)
        assertFalse(defaults.bankSyncEnabled)
        assertTrue(defaults.csvJsonBackupFree)
        assertTrue(defaults.announcementChannelEnabled)

        val parsed = RemoteValues.fromMap(
            mapOf(
                "max_wallets_free" to 9L,
                "group_sharing_enabled" to true,
                "in_app_notice" to
                    "{\"id\":\"n1\",\"title\":\"Hello\"," +
                    "\"body\":\"World\"}",
                "min_supported_version" to "garbage"
            )
        )
        assertEquals(9, parsed.maxWalletsFree)
        assertTrue(parsed.groupSharingEnabled)
        assertEquals("n1", parsed.announcementId)
        assertEquals("Hello", parsed.announcementTitle)
        assertEquals("World", parsed.announcementBody)
        // Malformed values fall back to defaults, never crash.
        assertEquals(1, parsed.minSupportedVersion)
    }

    @Test
    fun authErrorMapping() {
        assertEquals(
            AuthErrorKind.WRONG_CREDENTIALS,
            AuthErrorMapping.fromCode("ERROR_WRONG_PASSWORD")
        )
        assertEquals(
            AuthErrorKind.EMAIL_IN_USE,
            AuthErrorMapping.fromCode("ERROR_EMAIL_ALREADY_IN_USE")
        )
        assertEquals(
            AuthErrorKind.NETWORK,
            AuthErrorMapping.fromCode("ERROR_NETWORK_REQUEST_FAILED")
        )
        assertEquals(
            AuthErrorKind.REQUIRES_RECENT_LOGIN,
            AuthErrorMapping.fromCode("ERROR_REQUIRES_RECENT_LOGIN")
        )
        assertEquals(
            AuthErrorKind.UNKNOWN,
            AuthErrorMapping.fromCode(null)
        )
    }

    @Test
    fun firstAutoSyncCloudWinsSeedCollisionButKeepsUniqueRows() {
        // Fresh install: seeded default category (newer updatedAt)
        // collides with the user's cloud copy; unique local rows
        // still upload and unique cloud rows still restore.
        val result = SyncMerge.merge(
            local = listOf(
                row("cat_exp_food", 9000, name = "Food & Dining"),
                row("local_only", 9000)
            ),
            cloud = listOf(
                row("cat_exp_food", 1000, name = "My Food"),
                row("cloud_only", 1000)
            ),
            lastSyncAt = 0,
            now = 10000,
            cloudWinsCollisions = true
        )
        assertEquals(listOf("local_only"), result.toPush.map { it.id })
        assertEquals(
            setOf("cat_exp_food", "cloud_only"),
            result.toApply.map { it.id }.toSet()
        )
        assertTrue(result.conflicts.isEmpty())
    }
}
