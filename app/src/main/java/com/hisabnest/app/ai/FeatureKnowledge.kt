package com.hisabnest.app.ai

/**
 * Feature / how-to knowledge base for the AI Advisor.
 *
 * Every entry states where the feature lives in the real app and the
 * exact steps, in English, Bangla and Banglish. The on-device engine
 * answers how-to questions from here (no invented screens), and a
 * compact version ([promptBlock]) is included in the Gemini prompt
 * so Gemini answers how-to questions with the same real paths.
 *
 * Paths were verified against the navigation graph: bottom tabs are
 * Home, History, Regulars and Stats; Settings opens from Home and is
 * grouped into Profile, AI and automation, Life, General, Security,
 * Notifications, Your data, Widgets and About.
 */
data class FeatureHelp(
    val id: String,
    /** EN/BN/Banglish names; trailing "*" means prefix match. */
    val keywords: List<String>,
    val english: String,
    val bangla: String,
    val banglish: String,
    /** One compact line for the Gemini prompt feature map. */
    val promptLine: String
)

object FeatureKnowledge {

    private fun e(
        id: String,
        keywords: List<String>,
        english: String,
        bangla: String,
        banglish: String,
        promptLine: String
    ) = FeatureHelp(id, keywords, english, bangla, banglish, promptLine)

    val entries: List<FeatureHelp> = listOf(
        e(
            "arrange_home",
            listOf("arrange home", "home sajano", "home sajan", "home arrange", "section sajano", "হোম সাজানো", "হোম সাজান"),
            "Scroll to the very bottom of Home and tap \"Arrange Home\". Everything on Home is in one combined list (Balance, Wallets, Quick actions, Quick log, Bills, Goals, Debts, Budget, Forecast, Financial health, Top categories, Cash flow, Weekend cap, Investments, Shopping lists, Warranty, Recent, Quick shortcuts); use the arrows to move any of them up or down, turn anything off to hide it, then tap Done. Quick shortcuts is the 4x2 feature box: its first seven chosen features show with More last; tap More to open every feature, add one with +, remove with X, and arrange the order with the arrows. The arrangement is saved per profile, and \"Reset to default\" restores the original order.",
            "Home-এর একদম নিচে গিয়ে \"Arrange Home\" চাপুন। Home-এর সবকিছু একটাই combined list-এ আছে (Balance, Wallets, Quick actions, Quick log, Bills, Goals, Debts, Budget, Forecast, Financial health, Top categories, Cash flow, Weekend cap, Investments, Shopping lists, Warranty, Recent, Quick shortcuts); তীর চিহ্ন দিয়ে যেকোনোটা উপরে-নিচে সরান, বন্ধ করলে লুকিয়ে যাবে, তারপর Done চাপুন। Quick shortcuts হলো 4x2 feature box: বেছে নেওয়া প্রথম সাতটি feature আর শেষে More দেখায়; More চাপলে সব feature খুলবে, + দিয়ে যোগ, X দিয়ে সরানো আর তীর চিহ্ন দিয়ে order সাজানো যাবে। সাজানোটি প্রতিটি profile-এর জন্য আলাদা save থাকে, আর \"Reset to default\" দিলে আগের order ফিরে আসবে।",
            "Home er ekdom niche giye \"Arrange Home\" tap koro. Home er shobkichu ekta-i combined list e ache (Balance, Wallets, Quick actions, Quick log, Bills, Goals, Debts, Budget, Forecast, Financial health, Top categories, Cash flow, Weekend cap, Investments, Shopping lists, Warranty, Recent, Quick shortcuts); tir chinno diye jekonota upore-niche sorao, off korle lukiye jabe, tarpor Done tap koro. Quick shortcuts holo 4x2 feature box: beche neya prothom sat-ti feature ar sheshe More dekhay; More tap korle shob feature khulbe, + diye add, X diye sorano ar tir chinno diye order sajano jabe. Sajano ta prottek profile er jonno alada save thake, ar \"Reset to default\" dile ager order fire ashbe.",
            "Arrange Home: bottom of Home > Arrange Home; one combined list reorders/hides everything on Home (sections and cards incl. Warranty together), per-profile, reset to default. Quick shortcuts 4x2 box: first seven chosen features + More last; More opens all features, + adds, X removes, arrows arrange order, per profile."
        ),
        e(
            "profiles",
            listOf("profile*", "personal business", "business profile", "enterprise", "প্রোফাইল", "ব্যবসা প্রোফাইল"),
            "Tap the profile chip on Home (next to your name) to switch profile, or go to Settings > Profile > Manage profiles to add, edit or delete one. Types are Personal, Business, Enterprise and Custom. Each profile keeps its own wallets, records, budgets and goals, so switching changes the data you see; your old data stays in the old profile.",
            "Profile বদলাতে Home-এ নামের পাশের profile chip চাপুন, অথবা Settings > Profile > Manage profiles থেকে নতুন profile যোগ, edit বা delete করুন। ধরন: Personal, Business, Enterprise ও Custom। প্রতিটি profile-এর নিজস্ব wallet, record, budget ও goal থাকে, তাই বদলালে দেখা তথ্য বদলে যায়; পুরনো তথ্য পুরনো profile-এই থাকে।",
            "Profile switch korte Home e namer pasher profile chip tap koro, othoba Settings > Profile > Manage profiles theke notun profile add, edit ba delete koro. Type: Personal, Business, Enterprise ar Custom. Prottek profile er nijer wallet, record, budget ar goal thake, tai switch korle dekha data bodle jay; purono data purono profile ei thake.",
            "Profiles (Personal/Business/Enterprise/Custom): switch via profile chip on Home; manage in Settings > Profile > Manage profiles; data is separate per profile."
        ),
        e(
            "group_invite",
            listOf("group invite", "invite code", "cloud group", "group join", "join group", "invite member", "গ্রুপ ইনভাইট", "ইনভাইট কোড"),
            "Go to Settings > AI and automation > Automation > Groups. Cloud groups need sign-in: sign in first at Settings > Profile > Account and cloud sync (Google or email). Then create a cloud group and share its invite code; the other person opens Groups, chooses join with code, and enters the code. Without sign-in, groups still work locally on this phone only.",
            "Settings > AI and automation > Automation > Groups-এ যান। Cloud group-এর জন্য আগে Settings > Profile > Account and cloud sync থেকে sign in করতে হবে (Google বা email)। তারপর cloud group তৈরি করে invite code শেয়ার করুন; অন্য জন Groups খুলে code দিয়ে join করবেন। Sign in ছাড়া group শুধু এই ফোনেই local ভাবে কাজ করে।",
            "Settings > AI and automation > Automation > Groups e jao. Cloud group er jonno age Settings > Profile > Account and cloud sync theke sign in korte hobe (Google ba email). Tarpor cloud group baniye invite code share koro; onno jon Groups khule code diye join korbe. Sign in chara group shudhu ei phone ei local vabe kaj kore.",
            "Group cloud invite: Settings > AI and automation > Automation > Groups; sign in required (Settings > Profile > Account and cloud sync); owner shares invite code, member joins with code; local groups work without sign-in."
        ),
        e(
            "groups",
            listOf("group*", "split expense", "shared expense", "গ্রুপ", "খরচ ভাগ"),
            "Go to Settings > AI and automation > Automation > Groups. Create a group (trip, mess, family, office), add members, then add shared expenses and who paid; HisabNest shows who owes whom and suggested settle-ups. You can also create your own expense record for your share.",
            "Settings > AI and automation > Automation > Groups-এ যান। Group তৈরি করুন (trip, mess, family, office), member যোগ করুন, তারপর shared খরচ ও কে দিয়েছে তা যোগ করুন; কে কার কাছে কত পাবে আর settle-up সাজেশন দেখাবে। নিজের অংশের জন্য নিজের expense record-ও তৈরি করা যায়।",
            "Settings > AI and automation > Automation > Groups e jao. Group banao (trip, mess, family, office), member add koro, tarpor shared khoroch ar ke diyeche ta add koro; ke kar kache koto pabe ar settle-up suggestion dekhabe. Nijer ongsher jonno nijer expense record o banano jay.",
            "Groups: Settings > AI and automation > Automation > Groups; members, shared expenses, who-owes-whom, settle-up."
        ),
        e(
            "loyalty_scan",
            listOf("qr scan", "qr code scan", "barcode scan", "scan loyalty", "loyalty scan", "scan card", "loyalty qr", "qr code", "scan qr", "loyalty barcode", "কিউআর স্ক্যান", "বারকোড স্ক্যান"),
            "Go to Settings > Life > Loyalty cards and tap the scan icon at the top. Allow camera permission, point the camera at the card's QR code or barcode, and the number and format fill in automatically; add the store name and save. You can also type the number manually with Add card.",
            "Settings > Life > Loyalty cards-এ গিয়ে উপরের scan icon চাপুন। Camera permission দিন, card-এর QR code বা barcode-এর দিকে camera ধরুন, number ও format নিজে থেকে বসে যাবে; store-এর নাম দিয়ে save করুন। Add card দিয়ে হাতে লিখেও যোগ করা যায়।",
            "Settings > Life > Loyalty cards e giye uporer scan icon tap koro. Camera permission dao, card er QR code ba barcode er dike camera dhoro, number ar format nije theke boshe jabe; store er nam diye save koro. Add card diye hate likheo add kora jay.",
            "Loyalty QR/barcode scan: Settings > Life > Loyalty cards > scan icon; allow camera, scan fills number+format, add store name, save."
        ),
        e(
            "loyalty",
            listOf("loyalty*", "store card", "লয়ালটি", "স্টোর কার্ড"),
            "Loyalty cards live in Settings > Life > Loyalty cards. Add a card by typing the number or scanning its QR/barcode, then tap a card to show its barcode at the counter. Mark favorites to keep them on top.",
            "Loyalty card আছে Settings > Life > Loyalty cards-এ। Number লিখে বা QR/barcode scan করে card যোগ করুন, তারপর card চাপলেই counter-এ দেখানোর barcode আসবে। Favorite করলে উপরে থাকবে।",
            "Loyalty card ache Settings > Life > Loyalty cards e. Number likhe ba QR/barcode scan kore card add koro, tarpor card tap korlei counter e dekhanor barcode ashbe. Favorite korle upore thakbe.",
            "Loyalty cards: Settings > Life > Loyalty cards; add manually or scan, tap to show barcode."
        ),
        e(
            "paytrack",
            listOf("pay and track", "paytrack", "pay track", "notification track", "auto detect payment", "পে অ্যান্ড ট্র্যাক"),
            "Pay and Track auto-detects payments from finance app notifications (like bKash or your bank) and puts them in a review inbox, so you confirm each record instead of typing it. Turn it on in Settings > AI and automation > Automation > Pay and Track, allow notification access, choose which apps to watch and the wallet records go to. It is off by default and reads nothing while off; small amounts can auto-create only if you set that limit yourself.",
            "Pay and Track finance app-এর notification (যেমন বিকাশ বা ব্যাংক) থেকে payment নিজে থেকে ধরে review inbox-এ রাখে, যাতে লিখতে না হয়ে confirm করলেই record হয়। Settings > AI and automation > Automation > Pay and Track থেকে চালু করুন, notification access দিন, কোন app দেখবে আর কোন wallet-এ record যাবে তা বাছুন। এটি default বন্ধ থাকে, বন্ধ থাকলে কিছুই পড়ে না; ছোট amount auto-create হবে শুধু আপনি limit বসালে।",
            "Pay and Track finance app er notification (jemon bKash ba bank) theke payment nije theke dhore review inbox e rakhe, jate likhte na hoye confirm korlei record hoy. Settings > AI and automation > Automation > Pay and Track theke chalu koro, notification access dao, kon app dekhbe ar kon wallet e record jabe ta bacho. Eta default bondho thake, bondho thakle kichui pore na; chhoto amount auto-create hobe shudhu tumi limit bosale.",
            "Pay and Track: Settings > AI and automation > Automation > Pay and Track; reads selected finance-app notifications into a review inbox for confirmation; off by default, needs notification access."
        ),
        e(
            "magic_rules",
            listOf("magic rule*", "auto categorize", "automation rule*", "ম্যাজিক রুল"),
            "Magic Rules auto-organize new records: for example \"when the note contains bazar, set category Groceries\". Create them in Settings > AI and automation > Automation > Magic Rules > Add rule: pick conditions (type, category, wallet, amount, note/payee contains) and actions (set category, add label, append note, move wallet, split percent to a goal). You can test with a sample and apply to existing records.",
            "Magic Rules নতুন record নিজে থেকে সাজায়: যেমন \"note-এ bazar থাকলে category Groceries\"। Settings > AI and automation > Automation > Magic Rules > Add rule থেকে তৈরি করুন: condition বাছুন (type, category, wallet, amount, note/payee-তে যা আছে) আর action বাছুন (category বসানো, label, note যোগ, wallet বদল, goal-এ percent ভাগ)। Sample দিয়ে test ও পুরনো record-এ apply করা যায়।",
            "Magic Rules notun record nije theke sajay: jemon \"note e bazar thakle category Groceries\". Settings > AI and automation > Automation > Magic Rules > Add rule theke banao: condition bacho (type, category, wallet, amount, note/payee te ja ache) ar action bacho (category bosano, label, note jog, wallet bodol, goal e percent vag). Sample diye test ar purono record e apply kora jay.",
            "Magic Rules: Settings > AI and automation > Automation > Magic Rules; condition -> action auto-categorize rules, test with sample, apply to existing."
        ),
        e(
            "bank_sync",
            listOf("bank sync", "bank connect", "reconcile", "statement import", "ব্যাংক সিঙ্ক"),
            "There is no direct bank connection. In Settings > AI and automation > Automation > Bank, you can import a bank statement file (PDF, statement photo, CSV, Excel or JSON) through Import, and reconcile manually by entering the bank balance to create an adjustment. HisabNest never asks for bank passwords.",
            "সরাসরি ব্যাংক connection নেই। Settings > AI and automation > Automation > Bank থেকে statement file (PDF/CSV/Excel/JSON) Import করা যায়, আর ব্যাংক balance লিখে manual reconcile করে adjustment তৈরি করা যায়। HisabNest কখনো ব্যাংক password চায় না।",
            "Sorashori bank connection nai. Settings > AI and automation > Automation > Bank theke statement file (PDF/CSV/Excel/JSON) Import kora jay, ar bank balance likhe manual reconcile kore adjustment banano jay. HisabNest kokhono bank password chay na.",
            "Bank: no direct bank connection or passwords; Settings > AI and automation > Automation > Bank for statement import + manual reconciliation."
        ),
        e(
            "ai_key",
            listOf("ai key", "gemini key", "api key", "gemini setup", "জেমিনি কী", "এপিআই কী"),
            "Go to Settings > AI and automation > AI hub > AI settings. Tap \"Get a free key\": sign in at Google AI Studio, tap Create API key, copy it, come back, paste it, tap Save, then turn on the consent switch so AI can answer. The key is encrypted on this phone. Without a key, the advisor still works fully on-device.",
            "Settings > AI and automation > AI hub > AI settings-এ যান। \"Get a free key\" চাপুন: Google AI Studio-তে sign in করে Create API key চাপুন, key copy করে ফিরে এসে paste করুন, Save চাপুন, তারপর consent switch চালু করুন যাতে AI উত্তর দিতে পারে। Key এই ফোনেই encrypted থাকে। Key ছাড়াও advisor পুরোপুরি on-device কাজ করে।",
            "Settings > AI and automation > AI hub > AI settings e jao. \"Get a free key\" tap koro: Google AI Studio te sign in kore Create API key tap koro, key copy kore fire eshe paste koro, Save tap koro, tarpor consent switch chalu koro jate AI uttor dite pare. Key ei phone ei encrypted thake. Key charao advisor puropuri on-device kaj kore.",
            "AI key: Settings > AI and automation > AI hub > AI settings > Get a free key (Google AI Studio), paste, Save, consent on; on-device advisor works without a key."
        ),
        e(
            "ai",
            listOf("ai advisor", "ai hub", "ai report", "receipt scan", "text parser", "ai memory", "এআই", "রসিদ স্ক্যান"),
            "Home AI button opens the AI Advisor chat directly; its header has AI report and AI settings icons. The AI hub is also in Settings > AI and automation > AI hub. It has the AI Advisor chat, a six-section AI report, receipt scanning (photograph a receipt and confirm the record), and a text parser (paste an SMS/message and confirm each record). Everything works on-device without a key; an AI key is optional. AI memory learns your category/wallet patterns on this phone only and can be viewed or cleared in AI settings. AI settings also loads only the free AI models for your saved key (paid, Pro and Preview models stay hidden) so you can select one or use Automatic.",
            "Home-এর AI button সরাসরি AI Advisor chat খোলে; chat header-এ AI report ও AI settings icon আছে। AI hub Settings > AI and automation > AI hub-এও আছে। এতে আছে AI Advisor chat, ছয় অংশের AI report, receipt scan (রসিদের ছবি তুলে record confirm) আর text parser (SMS/message paste করে প্রতিটি record confirm)। Key ছাড়া সব on-device কাজ করে; AI key ঐচ্ছিক। AI memory এই ফোনেই আপনার category/wallet pattern শেখে, AI settings থেকে দেখা বা মোছা যায়। AI settings-এ saved key-r শুধু free AI model load করে একটি select করা বা Automatic রাখা যায় (paid, Pro আর Preview model hide থাকে)।",
            "Home er AI button direct AI Advisor chat khole; chat header e AI report ar AI settings icon ache. AI hub Settings > AI and automation > AI hub eo ache. Ete ache AI Advisor chat, chhoy ongsher AI report, receipt scan (roshider chhobi tule record confirm) ar text parser (SMS/message paste kore prottek record confirm). Key chara shob on-device kaj kore; AI key oicchik. AI memory ei phone ei tomar category/wallet pattern shekhe, AI settings theke dekha ba mocha jay. AI settings e saved key-r shudhu free AI model load kore ekta select kora ba Automatic rakha jay (paid, Pro ar Preview model hide thake).",
            "Home AI opens Advisor chat directly (report/settings icons in chat header); AI hub: Settings > AI and automation > AI hub; Advisor chat, AI report, receipt scan, text parser; on-device without key; AI memory local only, clearable in AI settings; online AI answers also teach the on-device AI question patterns (keywords only, never the question/answer) so similar questions work offline; AI settings lists only free models for the saved key (paid/Pro/Preview hidden) for selection or Automatic."
        ),
        e(
            "warranty",
            listOf("warranty*", "ওয়ারেন্টি", "ওয়ারেন্টি"),
            "Warranty status also shows on the Home Warranty card (turn it on/off in Arrange Home at the bottom of Home); tap a product there for details. Full warranty list is in Settings > Life > Warranty. Tap Add warranty, enter the product, purchase date and warranty months (brand/shop/serial/photo optional, and you can link an expense record). HisabNest reminds you 30 days and 7 days before expiry and on the expiry day.",
            "Warranty status Home-এর Warranty card-এও দেখা যায় (Home-এর নিচে Arrange Home থেকে on/off করা যায়); product চাপলে details খোলে। পুরো list Settings > Life > Warranty-তে। Add warranty চেপে product, কেনার তারিখ ও warranty মাস লিখুন (brand/shop/serial/photo ঐচ্ছিক, expense record link-ও করা যায়)। মেয়াদ শেষের ৩০ দিন ও ৭ দিন আগে এবং শেষের দিনে reminder আসবে।",
            "Warranty status Home er Warranty card eo dekha jay (Home er niche Arrange Home theke on/off kora jay); product tap korle details khole. Puro list Settings > Life > Warranty te. Add warranty chepe product, kenar tarikh ar warranty mash likho (brand/shop/serial/photo oicchik, expense record link o kora jay). Meyad shesher 30 din ar 7 din age ebong shesher dine reminder ashbe.",
            "Warranty: Settings > Life > Warranty > Add warranty; product, purchase date, months, optional photo/linked record; reminders 30/7 days before and on expiry."
        ),
        e(
            "consumables",
            listOf("consumable*", "quick log", "cha cigarette", "কনজিউমেবল"),
            "Consumables are in Settings > Life > Consumables (also Home > Quick log). Add an item with its unit price and optional daily/monthly limit, then tap it on Home to log one unit as an expense instantly. The gear in Consumables opens its settings.",
            "Consumables আছে Settings > Life > Consumables-এ (Home > Quick log থেকেও)। Item যোগ করুন unit price ও ঐচ্ছিক daily/monthly limit দিয়ে, তারপর Home-এ item চাপলেই এক unit expense হিসেবে log হয়ে যাবে। Consumables-এর gear থেকে এর settings খুলবে।",
            "Consumables ache Settings > Life > Consumables e (Home > Quick log thekeo). Item add koro unit price ar oicchik daily/monthly limit diye, tarpor Home e item tap korlei ek unit expense hishebe log hoye jabe. Consumables er gear theke er settings khulbe.",
            "Consumables: Settings > Life > Consumables (Home Quick log); unit price + optional limits, tap to log one unit as expense."
        ),
        e(
            "investments",
            listOf("investment*", "share market", "stock*", "বিনিয়োগ", "শেয়ার"),
            "Investments are in Settings > Life > Investments. Add an investment account, add holdings, and record buys/sells and cash. Prices are updated manually by you; HisabNest does not fetch live market prices.",
            "Investments আছে Settings > Life > Investments-এ। Investment account যোগ করুন, holding যোগ করুন, buy/sell ও cash লিখুন। দাম আপনাকে নিজে update করতে হয়; HisabNest live market price আনে না।",
            "Investments ache Settings > Life > Investments e. Investment account add koro, holding add koro, buy/sell ar cash likho. Dam tomake nije update korte hoy; HisabNest live market price ane na.",
            "Investments: Settings > Life > Investments; accounts, holdings, buy/sell, cash; prices manual, no live market feed."
        ),
        e(
            "shopping",
            listOf("shopping list*", "bazar list", "কেনাকাটার তালিকা", "বাজারের লিস্ট"),
            "Shopping lists are in Settings > Life > Shopping lists. Create a list, add items with quantity and estimated price, check items off while shopping, then convert the checked items into an expense record.",
            "Shopping list আছে Settings > Life > Shopping lists-এ। List তৈরি করে quantity ও আনুমানিক দামসহ item যোগ করুন, কেনার সময় check করুন, তারপর checked itemগুলো expense record-এ convert করুন।",
            "Shopping list ache Settings > Life > Shopping lists e. List baniye quantity ar anumanik dam shoho item add koro, kenar somoy check koro, tarpor checked item gulo expense record e convert koro.",
            "Shopping lists: Settings > Life > Shopping lists; items with qty/est. price, check off, convert checked to expense."
        ),
        e(
            "invoice",
            listOf("invoice*", "order*", "ইনভয়েস", "অর্ডার"),
            "Invoices and orders are in Settings > Life > Invoices and orders. Create an invoice with client, items, tax/discount and due date, track paid/partial/unpaid, and record payment into a wallet. Orders track supplier orders and expected dates.",
            "Invoice ও order আছে Settings > Life > Invoices and orders-এ। Client, item, tax/discount ও due date দিয়ে invoice তৈরি করুন, paid/partial/unpaid দেখুন, payment wallet-এ record করুন। Order-এ supplier order ও expected date থাকে।",
            "Invoice ar order ache Settings > Life > Invoices and orders e. Client, item, tax/discount ar due date diye invoice banao, paid/partial/unpaid dekho, payment wallet e record koro. Order e supplier order ar expected date thake.",
            "Invoices/orders: Settings > Life > Invoices and orders; client, items, tax/discount, due date, payment to wallet."
        ),
        e(
            "receipts",
            listOf("receipt*", "রসিদ"),
            "Receipts are in Settings > Life > Receipts. Add a receipt photo and link it to a record (or attach from a record's detail page); photos stay on this phone and in your backup.",
            "Receipts আছে Settings > Life > Receipts-এ। Receipt-এর ছবি যোগ করে record-এর সঙ্গে link করুন (record detail থেকেও attach করা যায়); ছবি এই ফোনে ও আপনার backup-এ থাকে।",
            "Receipts ache Settings > Life > Receipts e. Receipt er chhobi add kore record er sathe link koro (record detail thekeo attach kora jay); chhobi ei phone e ar tomar backup e thake.",
            "Receipts: Settings > Life > Receipts; add photo, link to record; stored on phone + backup."
        ),
        e(
            "contacts",
            listOf("contact*", "people", "কন্টাক্ট", "যোগাযোগ"),
            "Contacts are in Settings > Life > Contacts. Add people and shops (phone/email/address optional) to link with loans, invoices and records. Tap a contact to see all their transactions with income/expense totals, or in History search the contact name or pick them under Filters > Contact.",
            "Contacts আছে Settings > Life > Contacts-এ। মানুষ ও দোকান যোগ করুন (phone/email/address ঐচ্ছিক), loan, invoice ও record-এর সঙ্গে link করুন। Contact-এ tap করলেই তার সব transaction ও income/expense total দেখবেন; History-তে contact-এর নাম search করলেও হবে, অথবা Filters > Contact থেকে বাছুন।",
            "Contacts ache Settings > Life > Contacts e. Manush ar dokan add koro (phone/email/address oicchik), loan, invoice ar record er sathe link koro. Contact e tap korlei tar shob transaction ar income/expense total dekhba; History te contact er nam search korleo hobe, othoba Filters > Contact theke bacho.",
            "Contacts: Settings > Life > Contacts; people/shops linked to loans, invoices, records; tap a contact for all their transactions + income/expense totals; History search by contact name or Filters > Contact."
        ),
        e(
            "places_labels",
            listOf("place*", "label*", "প্লেস", "লেবেল"),
            "Places and Labels are in Settings > Life. Places save where you spend; Labels tag records (like Eid or Office); tap a label to see all its transactions with income/expense totals, or in History search the label name or pick it under Filters > Labels.",
            "Places ও Labels আছে Settings > Life-এ। Places-এ কোথায় খরচ করেন তা save হয়; Labels দিয়ে record-এ tag (যেমন Eid বা Office) দিন; label-এ tap করলেই তার সব transaction ও income/expense total দেখবেন, অথবা History-তে label-এর নাম search করুন কিংবা Filters > Labels থেকে বাছুন।",
            "Places ar Labels ache Settings > Life e. Places e kothay khoroch koro ta save hoy; Labels diye record e tag (jemon Eid ba Office) dao; label e tap korlei tar shob transaction ar income/expense total dekhba, othoba History te label er nam search koro kingba Filters > Labels theke bacho.",
            "Places/Labels: Settings > Life > Places / Labels; places for spending locations; tap a label for all its transactions + totals; History search by label name or Filters > Labels."
        ),
        e(
            "backup",
            listOf("backup*", "restore", "ব্যাকআপ", "রিস্টোর"),
            "Go to Settings > Your data > Backup and restore. Create a backup file (set a password to encrypt it; without a password anyone with the file can read it), or turn on auto backup. To restore, choose the backup file there and enter its password if asked; the file is validated before anything changes.",
            "Settings > Your data > Backup and restore-এ যান। Backup file তৈরি করুন (password দিলে encrypted হবে; password ছাড়া file যার হাতে যাবে সে পড়তে পারবে), অথবা auto backup চালু করুন। Restore করতে ওখানেই backup file বাছুন, password চাইলে দিন; কিছু বদলানোর আগে file যাচাই হয়।",
            "Settings > Your data > Backup and restore e jao. Backup file banao (password dile encrypted hobe; password chara file jar hate jabe se porte parbe), othoba auto backup chalu koro. Restore korte okhanei backup file bacho, password chaile dao; kichu bodlanor age file jachai hoy.",
            "Backup/restore: Settings > Your data > Backup and restore; optional password encryption, auto backup, validated restore."
        ),
        e(
            "export",
            listOf("export*", "statement pdf", "excel export", "csv export", "এক্সপোর্ট", "স্টেটমেন্ট"),
            "Go to Settings > Your data > Export statement. Choose format (PDF, Excel, CSV or JSON), period, and optionally wallets/categories, preview the totals, then export or share the file. Export covers all profiles.",
            "Settings > Your data > Export statement-এ যান। Format বাছুন (PDF, Excel, CSV বা JSON), period বাছুন, চাইলে wallet/category বাছুন, মোট preview দেখে export বা share করুন। Export-এ সব profile আসে।",
            "Settings > Your data > Export statement e jao. Format bacho (PDF, Excel, CSV ba JSON), period bacho, chaile wallet/category bacho, mot preview dekhe export ba share koro. Export e shob profile ashe.",
            "Export: Settings > Your data > Export statement; PDF/Excel/CSV/JSON, period + wallet/category filters, preview, all profiles."
        ),
        e(
            "import",
            listOf("import*", "ইমপোর্ট"),
            "Go to Settings > Your data > Import records. Choose a CSV, Excel, JSON, bank PDF or statement photo file, map the columns, preview, then import. PDF statements and statement photos are read on the phone by OCR; password-protected PDFs must have the password removed first, and the preview must be checked before confirming. Duplicates are detected, unknown wallets/categories can be created, and the whole import can be undone for 24 hours. Imported records go to the active profile.",
            "Settings > Your data > Import records-এ যান। CSV, Excel, JSON, ব্যাংক PDF বা statement-এর ছবি বাছুন, column map করুন, preview দেখে import করুন। PDF statement আর statement-এর ছবি ফোনেই OCR দিয়ে পড়া হয়; পাসওয়ার্ড দেওয়া PDF-এর পাসওয়ার্ড আগে সরাতে হবে, আর confirm করার আগে preview মিলিয়ে দেখতে হবে। Duplicate ধরা পড়ে, অজানা wallet/category তৈরি করা যায়, আর পুরো import ২৪ ঘণ্টা undo করা যায়। Import করা record active profile-এ যায়।",
            "Settings > Your data > Import records e jao. CSV, Excel, JSON, bank PDF ba statement-er chobi bacho, column map koro, preview dekhe import koro. PDF statement ar statement-er chobi phone-ei OCR diye pora hoy; password deya PDF-er password age sorate hobe, ar confirm korar age preview miliye dekhte hobe. Duplicate dhora pore, ojana wallet/category banano jay, ar puro import 24 ghonta undo kora jay. Import kora record active profile e jay.",
            "Import: Settings > Your data > Import records; CSV/Excel/JSON/bank PDF/statement photo (on-device text/OCR, password must be removed), column mapping, preview, duplicate detection, 24h undo, active profile."
        ),
        e(
            "pin",
            listOf("pin", "app lock", "fingerprint", "biometric", "lock app", "পিন", "অ্যাপ লক", "ফিঙ্গারপ্রিন্ট"),
            "Go to Settings > Security. Turn on App lock and set a 4 or 6 digit PIN, optionally allow fingerprint/device credential unlock, choose lock timeout, and toggle hide balances or block screenshots there.",
            "Settings > Security-তে যান। App lock চালু করে ৪ বা ৬ digit PIN বসান, চাইলে fingerprint/device credential unlock দিন, lock timeout বাছুন, আর hide balances বা block screenshots ওখানেই আছে।",
            "Settings > Security te jao. App lock chalu kore 4 ba 6 digit PIN bosao, chaile fingerprint/device credential unlock dao, lock timeout bacho, ar hide balances ba block screenshots okhanei ache.",
            "PIN/app lock: Settings > Security; 4/6-digit PIN, biometric, lock timeout, hide balances, block screenshots."
        ),
        e(
            "widget",
            listOf("widget*", "home screen widget", "উইজেট"),
            "Go to Settings > Widgets. Add the balance widget or quick-add widget (your launcher may ask you to place it; if it does not support that, long-press the home screen and add HisabNest from Widgets). There you also choose show/hide balance, widget wallet and widget theme.",
            "Settings > Widgets-এ যান। Balance widget বা quick-add widget যোগ করুন (launcher জায়গা বসাতে বলতে পারে; support না করলে home screen long-press করে Widgets থেকে HisabNest যোগ করুন)। ওখানেই balance দেখানো/লুকানো, widget wallet ও theme বাছা যায়।",
            "Settings > Widgets e jao. Balance widget ba quick-add widget add koro (launcher jayga bosate bolte pare; support na korle home screen long-press kore Widgets theke HisabNest add koro). Okhanei balance dekhano/lukano, widget wallet ar theme bacha jay.",
            "Widgets: Settings > Widgets; balance + quick-add widgets, show-balance toggle, wallet, theme; or long-press home screen."
        ),
        e(
            "sync",
            listOf("sync*", "cloud sync", "সিঙ্ক", "ক্লাউড সিঙ্ক"),
            "Cloud sync is automatic: sign in with Google (or email) at Settings > Profile > Account and cloud sync and it turns on by itself - your data is restored, every change is backed up, and offline changes sync when the connection returns. No manual step is needed. The same screen has Sync now, the auto sync on/off switch, Wi-Fi only, and profile/settings sync. The first sync merges both sides, so nothing is deleted.",
            "Cloud sync অটোমেটিক: Settings > Profile > Account and cloud sync-এ Google (বা email) দিয়ে sign in করলেই নিজে থেকে চালু হয়ে যায় - তথ্য ফিরে আসে, প্রতিটি পরিবর্তন ব্যাকআপ হয়, আর offline পরিবর্তন সংযোগ ফিরলেই sync হয়। কোনো manual step লাগে না। একই screen-এ Sync now, auto sync on/off, Wi-Fi only আর profile/settings sync আছে। প্রথম sync দুই দিক merge করে, তাই কিছু মুছে যায় না।",
            "Cloud sync automatic: Settings > Profile > Account and cloud sync e Google (ba email) diye sign in korlei nije theke chalu hoye jay - data fire ashe, prottek change backup hoy, ar offline change connection firlei sync hoy. Kono manual step lage na. Ek-i screen e Sync now, auto sync on/off, Wi-Fi only ar profile/settings sync ache. Prothom sync dui dik merge kore, tai kichu muche jay na.",
            "Sync: automatic after Google/email sign-in (Settings > Profile > Account and cloud sync); restore + backup on change + offline queue; Sync now/auto on-off/Wi-Fi-only there; first sync merges."
        ),
        e(
            "account_login",
            listOf("login", "sign in", "sign up", "firebase", "google login", "account create", "লগইন", "সাইন ইন", "অ্যাকাউন্ট"),
            "Go to Settings > Profile > Account and cloud sync. Continue with Google, or create/sign in with email and password (verify your email from the link sent). An account is only needed for cloud sync and cloud groups; the app works fully as guest without one.",
            "Settings > Profile > Account and cloud sync-এ যান। Google দিয়ে চালিয়ে যান, অথবা email ও password দিয়ে account তৈরি/sign in করুন (পাঠানো link থেকে email verify করুন)। Account শুধু cloud sync ও cloud group-এর জন্য লাগে; ছাড়াও app পুরোপুরি guest হিসেবে চলে।",
            "Settings > Profile > Account and cloud sync e jao. Google diye chaliye jao, othoba email ar password diye account banao/sign in koro (pathano link theke email verify koro). Account shudhu cloud sync ar cloud group er jonno lage; charao app puropuri guest hishebe chole.",
            "Account login: Settings > Profile > Account and cloud sync; Google or email/password + verification; optional, guest mode works."
        ),
        e(
            "budget",
            listOf("budget*", "বাজেট"),
            "Go to Settings > Your data > Budgets (also from Stats or the Home dashboard). Tap + to add a budget: choose overall or a category, set the limit for the cycle, and save. Smart Budget there suggests limits from your past spending. Alerts can warn you before the limit.",
            "Settings > Your data > Budgets-এ যান (Stats বা Home dashboard থেকেও)। + চেপে budget যোগ করুন: overall বা category বাছুন, cycle-এর limit বসিয়ে save করুন। ওখানে Smart Budget আগের খরচ থেকে limit সাজেস্ট করে। Limit-এর আগে alert-ও পাওয়া যায়।",
            "Settings > Your data > Budgets e jao (Stats ba Home dashboard thekeo). + chepe budget add koro: overall ba category bacho, cycle er limit bosiye save koro. Okhane Smart Budget ager khoroch theke limit suggest kore. Limit er age alert o pawa jay.",
            "Budgets: Settings > Your data > Budgets (or Stats/Home dashboard) > +; overall/category, cycle limit, Smart Budget suggestions, alerts."
        ),
        e(
            "wallets",
            listOf("wallet*", "ওয়ালেট"),
            "Wallets are on Home (Wallets > Manage) and in Settings > Your data > Wallets. Tap + to add cash, bank, bKash/Nagad-type mobile banking, card or savings wallets with opening balance and currency. Tap a wallet to see its records, adjust balance, hide or archive it.",
            "Wallet আছে Home-এ (Wallets > Manage) ও Settings > Your data > Wallets-এ। + চেপে cash, bank, বিকাশ/নগদ ধরনের mobile banking, card বা savings wallet যোগ করুন opening balance ও currency দিয়ে। Wallet চাপলে তার record, balance adjust, hide/archive পাবেন।",
            "Wallet ache Home e (Wallets > Manage) ar Settings > Your data > Wallets e. + chepe cash, bank, bKash/Nagad dhoroner mobile banking, card ba savings wallet add koro opening balance ar currency diye. Wallet tap korle tar record, balance adjust, hide/archive pabe.",
            "Wallets: Home Wallets > Manage or Settings > Your data > Wallets > +; cash/bank/MFS/card/savings, opening balance, currency."
        ),
        e(
            "notes",
            listOf(
                "note rakh*", "note likh*", "note add", "notes",
                "hisab rakh*", "hishab rakh*", "track rakh*",
                "লিখে রাখ", "নোট রাখ", "হিসাব রাখ"
            ),
            "There is no separate notes page; keep a note on the record itself. Tap + and add the record (for money taken from your father's work, Income into the wallet you received it in, or a Loan if you must pay it back), write the detail in the Note field (for example \"Babar kaj theke nilam\"), and add a Label like \"Baba\" and the Contact if you want. Later, History search finds it by that note, label or contact name (or Filters > Contact/Labels), and tapping the contact or label in Settings > Life shows all those transactions with totals. For a running amount owed to or by a person, use Loans instead: it tracks the outstanding balance and payments.",
            "আলাদা notes page নেই; note record-এর সঙ্গেই রাখুন। + চেপে record যোগ করুন (বাবার কাজ থেকে নেওয়া টাকা যে wallet-এ পেয়েছেন সেখানে Income, ফেরত দিতে হলে Loan), Note field-এ বিস্তারিত লিখুন (যেমন \"বাবার কাজ থেকে নিলাম\"), চাইলে \"Baba\" Label ও Contact যোগ করুন। পরে History search-এ ওই note, label বা contact-এর নাম লিখলেই (অথবা Filters > Contact/Labels থেকে) সব record একসঙ্গে পাবেন, আর Settings > Life-এ contact/label-এ tap করলে সব transaction ও total দেখবেন। কোনো ব্যক্তির সঙ্গে চলমান পাওনা/দেনার হিসাবের জন্য Loans ব্যবহার করুন: বাকি balance ও payment সেখানে থাকে।",
            "Alada notes page nai; note record er sathei rakho. + chepe record add koro (babar kaj theke neya taka je wallet e peyecho sekhane Income, ferot dite hole Loan), Note field e detail likho (jemon \"Babar kaj theke nilam\"), chaile \"Baba\" Label ar Contact add koro. Pore History search e oi note, label ba contact er nam likhlei (othoba Filters > Contact/Labels theke) shob record eksathe pabe, ar Settings > Life e contact/label e tap korle shob transaction ar total dekhba. Kono bektir sathe choloman pawna/denar hisaber jonno Loans use koro: baki balance ar payment sekhane thake.",
            "Notes: no separate notes page; use the record Note field plus optional Label/Contact, find later via History search by note/label/contact or Filters > Contact/Labels, tap contact/label for all transactions + totals; money taken from father's work = Income with note (Loan if repayable); Loans track running person balances."
        ),
        e(
            "records",
            listOf("record*", "add expense", "add income", "transfer record", "history search", "রেকর্ড", "খরচ যোগ", "আয় যোগ"),
            "Tap the + button and choose Expense, Income or Transfer (also Scan receipt, Paste text, Quick consumable, Add bill, Add loan). Enter amount, wallet and category, then save. History tab lists all records with search and filters; tap a record to edit, duplicate or delete it (deleted records go to Trash). You can also just tell me here, like \"bazar 500 taka\", and confirm the card.",
            "+ button চেপে Expense, Income বা Transfer বাছুন (Scan receipt, Paste text, Quick consumable, Add bill, Add loan-ও আছে)। Amount, wallet ও category দিয়ে save করুন। History tab-এ সব record search ও filterসহ থাকে; record চাপলে edit, duplicate বা delete করা যায় (delete হলে Trash-এ যায়)। এখানে আমাকে \"বাজার ৫০০ টাকা\" বললেও card confirm করে যোগ হবে।",
            "+ button chepe Expense, Income ba Transfer bacho (Scan receipt, Paste text, Quick consumable, Add bill, Add loan o ache). Amount, wallet ar category diye save koro. History tab e shob record search ar filter shoho thake; record tap korle edit, duplicate ba delete kora jay (delete hole Trash e jay). Ekhane amake \"bazar 500 taka\" bolleo card confirm kore add hobe.",
            "Records: + button > Expense/Income/Transfer (+ scan/paste/quick/bill/loan); History tab search/filter, tap to edit/duplicate/delete to Trash."
        ),
        e(
            "categories",
            listOf("categor*", "ক্যাটাগরি", "খাত"),
            "Categories are in Settings > Your data > Categories (also Home Quick shortcuts > More). Add expense/income categories and subcategories with icon and colour; deleting a category can move its records to another category or send them to Trash.",
            "Categories আছে Settings > Your data > Categories-এ (Home Quick shortcuts > More-এও)। Icon ও রঙ দিয়ে expense/income category ও subcategory যোগ করুন; category delete করলে record অন্য category-তে সরানো বা Trash-এ পাঠানো যায়।",
            "Categories ache Settings > Your data > Categories e (Home Quick shortcuts > More eo). Icon ar rong diye expense/income category ar subcategory add koro; category delete korle record onno category te sorano ba Trash e pathano jay.",
            "Categories: Settings > Your data > Categories; expense/income + subcategories, delete moves records or trashes them."
        ),
        e(
            "templates_trash",
            listOf("template*", "trash", "deleted record*", "টেমপ্লেট", "ট্র্যাশ"),
            "Templates and Trash are in Settings > Your data (also Home Quick shortcuts > More). Save a repeated record as a template and reuse it in one tap. Deleted records wait in Trash where you can restore them or delete forever.",
            "Templates ও Trash আছে Settings > Your data-তে (Home Quick shortcuts > More-এও)। বারবারের record template হিসেবে save করে এক চাপে আবার ব্যবহার করুন। Delete করা record Trash-এ থাকে, সেখান থেকে restore বা চিরতরে delete করা যায়।",
            "Templates ar Trash ache Settings > Your data te (Home Quick shortcuts > More eo). Barbarer record template hishebe save kore ek chape abar bebohar koro. Delete kora record Trash e thake, sekhan theke restore ba chirotore delete kora jay.",
            "Templates/Trash: Settings > Your data > Templates / Trash; reuse repeated records; restore or permanently delete."
        ),
        e(
            "stats",
            listOf("stat*", "chart*", "report graph", "পরিসংখ্যান", "চার্ট"),
            "The Stats tab (bottom bar) shows cycle income/expense, category breakdown, trends and forecast, with shortcuts to Budgets, Loans, EMI and Cards. Change the period there to compare cycles.",
            "Stats tab-এ (নিচের bar) cycle-এর আয়/খরচ, category breakdown, trend ও forecast থাকে, সঙ্গে Budgets, Loans, EMI ও Cards-এর shortcut। ওখানে period বদলে cycle তুলনা করা যায়।",
            "Stats tab e (nicher bar) cycle er ay/khoroch, category breakdown, trend ar forecast thake, sathe Budgets, Loans, EMI ar Cards er shortcut. Okhane period bodle cycle tulona kora jay.",
            "Stats: Stats tab; cycle totals, category breakdown, trends, forecast, links to budgets/loans/EMI/cards."
        ),
        e(
            "bills",
            listOf("bill*", "planned payment*", "subscription*", "regulars", "বিল", "সাবস্ক্রিপশন"),
            "Bills live in the Regulars tab > Bills (also + button > Add bill). Add a bill with amount (fixed or variable), frequency and due date; pay, skip or snooze each occurrence and get reminders. Regulars also has Planned payments and Subscriptions tabs.",
            "Bill আছে Regulars tab > Bills-এ (+ button > Add bill থেকেও)। Amount (fixed বা variable), frequency ও due date দিয়ে bill যোগ করুন; প্রতিবার pay, skip বা snooze করুন, reminder পাবেন। Regulars-এ Planned payments ও Subscriptions tab-ও আছে।",
            "Bill ache Regulars tab > Bills e (+ button > Add bill thekeo). Amount (fixed ba variable), frequency ar due date diye bill add koro; protibar pay, skip ba snooze koro, reminder pabe. Regulars e Planned payments ar Subscriptions tab o ache.",
            "Bills/planned/subscriptions: Regulars tab; add bill amount/frequency/due date, pay/skip/snooze occurrences, reminders."
        ),
        e(
            "goals",
            listOf("goal*", "vault", "savings goal", "লক্ষ্য", "গোল", "ভল্ট"),
            "Goals are on Home (Goals > View all) and in Settings > Your data > Goals. Tap + to set a target amount and date, then open the goal to add or withdraw funds from a wallet. The Vault inside Goals is a separate pot kept outside daily spending.",
            "Goal আছে Home-এ (Goals > View all) ও Settings > Your data > Goals-এ। + চেপে target amount ও date বসান, তারপর goal খুলে wallet থেকে টাকা যোগ বা তোলা যায়। Goals-এর ভিতরের Vault আলাদা পাত্র, দৈনন্দিন খরচের বাইরে থাকে।",
            "Goal ache Home e (Goals > View all) ar Settings > Your data > Goals e. + chepe target amount ar date bosao, tarpor goal khule wallet theke taka jog ba tola jay. Goals er bhitorer Vault alada patro, doinondin khorocher baire thake.",
            "Goals/Vault: Home Goals or Settings > Your data > Goals > +; target/date, add/withdraw funds; Vault is a separate pot."
        ),
        e(
            "dps",
            listOf("dps", "ডিপিএস"),
            "DPS plans are in Settings > Your data > DPS (also Regulars). Create a plan with institution, wallet, monthly installment, months and interest rate; mark installments paid and see maturity value.",
            "DPS plan আছে Settings > Your data > DPS-এ (Regulars-এও)। Institution, wallet, মাসিক কিস্তি, মাস ও সুদের হার দিয়ে plan তৈরি করুন; কিস্তি paid mark করুন, maturity value দেখুন।",
            "DPS plan ache Settings > Your data > DPS e (Regulars eo). Institution, wallet, mashik kisti, mash ar shuder har diye plan banao; kisti paid mark koro, maturity value dekho.",
            "DPS: Settings > Your data > DPS; institution, installment, months, rate, paid marking, maturity."
        ),
        e(
            "loan",
            listOf("loan*", "rin", "dhar", "ঋণ", "ধার", "লোন"),
            "Loans are in Settings > Your data > Loans (also + button > Add loan, and Home Debts). The wizard asks direction (I owe / owed to me), person or bank, principal, interest and months; open a loan to add payments, see the schedule, or settle early. Loan principal is never income or expense: taking a loan or getting repaid shows + in History and raises the wallet, giving a loan or repaying shows - and lowers it; only interest/fees count as income/expense. Telling me here (for example shihab er theke 3000 taka dhar niyechi) creates the same loan after you allow the card.",
            "Loan আছে Settings > Your data > Loans-এ (+ button > Add loan ও Home Debts থেকেও)। Wizard-এ direction (আমি ঋণী / আমার কাছে ঋণী), ব্যক্তি বা ব্যাংক, principal, সুদ ও মাস দিতে হয়; loan খুলে payment যোগ, schedule দেখা বা early settle করা যায়।",
            "Loan ache Settings > Your data > Loans e (+ button > Add loan ar Home Debts thekeo). Wizard e direction (ami rini / amar kache rini), bekti ba bank, principal, shud ar mash dite hoy; loan khule payment add, schedule dekha ba early settle kora jay. Loan er asol taka income-o na expense-o na: dhar nile ba ferot pele History te + dekhabe ar wallet barbe, dhar dile ba porishodh korle - dekhabe ar wallet kombe; shudhu shud/fee income/expense. Ekhane amake bolleo (jemon shihab er theke 3000 taka dhar niyechi) card allow korle eki loan toiri hobe.",
            "Loans: Settings > Your data > Loans (or + > Add loan); principal never income/expense, take/return +, give/repay -, interest/fee only income/expense; AI loan statement creates same loan on Allow."
        ),
        e(
            "emi",
            listOf("emi", "kisti plan", "ইএমআই", "কিস্তি"),
            "EMI plans are in Settings > Your data > EMI. Create a plan with total amount, tenure and rate, or open an expense record and convert it to EMI. Pay installments from the plan page and see remaining balance.",
            "EMI plan আছে Settings > Your data > EMI-তে। মোট amount, tenure ও হার দিয়ে plan তৈরি করুন, অথবা expense record খুলে EMI-তে convert করুন। Plan page থেকে কিস্তি pay করুন, বাকি balance দেখুন।",
            "EMI plan ache Settings > Your data > EMI te. Mot amount, tenure ar har diye plan banao, othoba expense record khule EMI te convert koro. Plan page theke kisti pay koro, baki balance dekho.",
            "EMI: Settings > Your data > EMI; create plan or convert an expense record, pay installments."
        ),
        e(
            "card",
            listOf("credit card*", "card due", "card bill", "ক্রেডিট কার্ড"),
            "Credit cards are in Settings > Your data > Credit cards. A card is a wallet of type Card with a limit, billing day and due day; open it to see used/limit and due amount, and pay the card bill from another wallet.",
            "Credit card আছে Settings > Your data > Credit cards-এ। Card হলো Card ধরনের wallet, limit, billing day ও due dayসহ; খুললে used/limit ও due amount দেখা যায়, অন্য wallet থেকে card bill pay করা যায়।",
            "Credit card ache Settings > Your data > Credit cards e. Card holo Card dhoroner wallet, limit, billing day ar due day shoho; khulle used/limit ar due amount dekha jay, onno wallet theke card bill pay kora jay.",
            "Credit cards: Settings > Your data > Credit cards; card wallet with limit/billing/due days, pay bill from another wallet."
        ),
        e(
            "calculators",
            listOf("calculator*", "ক্যালকুলেটর"),
            "Calculators are in Settings > Your data > Calculators: EMI, loan interest, early settlement, DPS maturity and savings goal calculators. They only calculate; nothing is saved unless you create the real plan.",
            "Calculators আছে Settings > Your data > Calculators-এ: EMI, loan interest, early settlement, DPS maturity ও savings goal calculator। এগুলো শুধু হিসাব করে; আসল plan তৈরি না করলে কিছু save হয় না।",
            "Calculators ache Settings > Your data > Calculators e: EMI, loan interest, early settlement, DPS maturity ar savings goal calculator. Egulo shudhu hisab kore; ashol plan na banale kichu save hoy na.",
            "Calculators: Settings > Your data > Calculators; EMI/loan/settlement/DPS/goal, calculation only."
        ),
        e(
            "notifications",
            listOf("notification*", "reminder*", "নোটিফিকেশন", "রিমাইন্ডার"),
            "Reminder settings are in Settings > Notifications: daily reminder and its time, bill reminders, budget alerts and goal milestone alerts. The notification center there lists past alerts; allow notification permission when asked.",
            "Reminder settings আছে Settings > Notifications-এ: daily reminder ও তার সময়, bill reminder, budget alert ও goal milestone alert। ওখানকার notification center-এ আগের alert থাকে; চাইলে notification permission দিন।",
            "Reminder settings ache Settings > Notifications e: daily reminder ar tar somoy, bill reminder, budget alert ar goal milestone alert. Okhankar notification center e ager alert thake; chaile notification permission dao.",
            "Notifications: Settings > Notifications; daily/bill/budget/goal reminders, notification center."
        ),
        e(
            "language",
            listOf("language", "bangla language", "english language", "vasha", "ভাষা"),
            "Go to Settings > General > Language and choose System, English, Bangla, Hindi, Urdu, Arabic, Spanish or French. English and Bangla are complete; the others are partial (core screens translated, the rest stays English for now). Your data does not change.",
            "Settings > General > Language-এ গিয়ে English বা Bangla বাছুন। পুরো app সঙ্গে সঙ্গে বদলে যাবে; আপনার তথ্য বদলাবে না।",
            "Settings > General > Language e giye English ba Bangla bacho. Puro app sathe sathe bodle jabe; tomar data bodlabe na.",
            "Language: Settings > General > Language; English/Bangla, immediate."
        ),
        e(
            "theme",
            listOf("theme", "dark mode", "light mode", "dynamic color", "থিম", "ডার্ক মোড"),
            "Go to Settings > General > Theme and choose System, Light or Dark. Custom colour there lets you pick the app accent colour. Cycle settings in the same General group combines the monthly cycle start day and the week start day (weekend is set automatically).",
            "Settings > General > Theme-এ গিয়ে System, Light বা Dark বাছুন। Dynamic colour-ও (Android 12+) ওখানে। Monthly cycle শুরুর দিন ও weekend দিন একই General group-এ।",
            "Settings > General > Theme e giye System, Light ba Dark bacho. Dynamic colour o (Android 12+) okhane. Monthly cycle shurur din ar weekend din eki General group e.",
            "Theme: Settings > General > Theme; System/Light/Dark, dynamic colour; cycle start + weekend days in General."
        ),
        e(
            "currency_cycle",
            listOf("currency change", "main currency", "monthly cycle", "cycle start", "মুদ্রা", "মাসিক চক্র"),
            "Main currency is in Settings > Profile. Cycle settings (monthly start day + week start day) is in Settings > General. Budgets, stats and my answers follow that cycle.",
            "Main currency আছে Settings > Profile-এ। Monthly cycle শুরুর দিন ও weekend দিন Settings > General-এ। Budget, stats আর আমার উত্তর সেই cycle অনুযায়ী হয়।",
            "Main currency ache Settings > Profile e. Monthly cycle shurur din ar weekend din Settings > General e. Budget, stats ar amar uttor sei cycle onujayi hoy.",
            "Currency: Settings > Profile; monthly cycle start + weekend days: Settings > General."
        ),
        e(
            "voice_input",
            listOf("voice*", "mic", "microphone", "kotha bole", "voice command", "ভয়েস", "মাইক"),
            "In the AI Advisor chat, tap the microphone and speak a short command like \"balance koto\", \"ajker khoroch\" or \"500 taka bazar\". Your speech becomes text and goes through the same advisor as typing: questions are answered from your records, and a record statement still shows a confirmation card before anything is saved. Allow microphone permission when asked.",
            "AI Advisor chat-এ microphone চেপে ছোট করে বলুন, যেমন \"balance koto\", \"আজকের খরচ\" বা \"৫০০ টাকা বাজার\"। আপনার কথা text হয়ে typing-এর মতোই advisor-এর কাছে যাবে: প্রশ্নের উত্তর record থেকে আসবে, আর record বললে save হওয়ার আগে confirmation card দেখাবে। চাইলে microphone permission দিন।",
            "AI Advisor chat e microphone tap kore chhoto kore bolo, jemon \"balance koto\", \"ajker khoroch\" ba \"500 taka bazar\". Tomar kotha text hoye typing er motoi advisor er kache jabe: proshner uttor record theke ashbe, ar record bolle save howar age confirmation card dekhabe. Chaile microphone permission dao.",
            "Voice input: microphone in AI Advisor chat; speech becomes text through the same advisor (\"balance koto\", \"ajker khoroch\", \"500 taka bazar\"); records still need confirmation card; mic permission required."
        ),
        e(
            "settings_groups",
            listOf("settings", "সেটিংস"),
            "Settings opens from Home. It is grouped: Profile (name, currency, profiles, account), AI and automation (AI hub, Pay and Track, Magic Rules, groups), Life (consumables, investments, shopping, invoices, loyalty, receipts, contacts, places, labels, warranty), General (language, theme, cycle), Security (PIN, fingerprint), Notifications, Your data (wallets, categories, budgets, goals, DPS, loans, cards, EMI, calculators, export, backup, import), Widgets and About. Tap a group to open its own page; back returns to the group list.",
            "Settings Home থেকে খোলে। Groupগুলো: Profile (নাম, currency, profile, account), AI and automation (AI hub, Pay and Track, Magic Rules, groups), Life (consumables, investments, shopping, invoices, loyalty, receipts, contacts, places, labels, warranty), General (language, theme, cycle), Security (PIN, fingerprint), Notifications, Your data (wallets, categories, budgets, goals, DPS, loans, cards, EMI, calculators, export, backup, import), Widgets ও About। Group চাপলে তার নিজের page খোলে; back দিলে group list-এ ফেরে।",
            "Settings Home theke khole. Group gulo: Profile (nam, currency, profile, account), AI and automation (AI hub, Pay and Track, Magic Rules, groups), Life (consumables, investments, shopping, invoices, loyalty, receipts, contacts, places, labels, warranty), General (language, theme, cycle), Security (PIN, fingerprint), Notifications, Your data (wallets, categories, budgets, goals, DPS, loans, cards, EMI, calculators, export, backup, import), Widgets ar About. Group tap korle tar nijer page khole; back dile group list e fere.",
            "Settings (from Home) groups: Profile, AI and automation, Life, General, Security, Notifications, Your data, Widgets, About; each opens its own page."
        )
    )

    private val byId: Map<String, FeatureHelp> = entries.associateBy { it.id }

    fun byId(id: String?): FeatureHelp? = id?.let { byId[it] }

    /**
     * Best matching entry for a how-to question, or null. The
     * engine's keyword matcher is called per keyword in an exact
     * and a fuzzy tier: any exact match beats every fuzzy match,
     * and within a tier the longest keyword wins: "group invite"
     * beats "group", "loyalty qr scan" beats "loyalty",
     * "language settings" beats "settings".
     */
    fun find(
        exactMatches: (List<String>) -> Boolean,
        fuzzyMatches: (List<String>) -> Boolean
    ): FeatureHelp? {
        var best: FeatureHelp? = null
        var bestScore = 0
        for (entry in entries) {
            for (keyword in entry.keywords) {
                // An exact keyword always beats a fuzzy one,
                // however long: "note" in a question must never
                // lose to "theme" fuzzy-matched from "theke".
                // Within each tier the longest keyword wins.
                val length = keyword.removeSuffix("*").length
                val score = when {
                    exactMatches(listOf(keyword)) -> 1000 + length
                    fuzzyMatches(listOf(keyword)) -> length
                    else -> 0
                }
                if (score > bestScore) {
                    best = entry
                    bestScore = score
                }
            }
        }
        return best
    }

    /**
     * Compact feature map for the Gemini prompt: real screens and
     * paths only, so how-to answers never invent a screen.
     */
    /**
     * Relevant-only feature map for one question. Sending all
     * 46 entries (full text for how-to/unknown) made every
     * Gemini answer wait on thousands of prompt tokens the
     * question never needed. The matched entry keeps its full
     * text, close keyword matches keep their compact line, and
     * an unmatched question falls back to the compact map so
     * no feature becomes unanswerable.
     */
    fun promptBlockFor(question: String, featureId: String?): String {
        val q = question.lowercase()
        val qTokens = Regex("[a-z0-9]+").findAll(q)
            .map { it.value }.toSet()
        fun score(entry: FeatureHelp): Int {
            var best = 0
            for (keyword in entry.keywords) {
                val key = keyword.removeSuffix("*").lowercase()
                val keyTokens = Regex("[a-z0-9]+").findAll(key)
                    .map { it.value }.toList()
                best = maxOf(best, when {
                    key.isNotBlank() && key in q -> 100 + key.length
                    keyTokens.isNotEmpty() &&
                        keyTokens.all { it in qTokens } ->
                        50 + key.length
                    keyTokens.any { it.length >= 4 && it in qTokens } ->
                        10
                    else -> 0
                })
            }
            if (entry.id.replace('_', ' ') in q) best += 80
            return best
        }
        val matched = byId(featureId)
        val related = entries
            .filter { it.id != matched?.id }
            .map { it to score(it) }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .take(if (matched == null) 6 else 5)
            .map { it.first }
        if (matched == null && related.isEmpty()) {
            return promptBlock(full = false)
        }
        return buildString {
            append("HisabNest feature map (relevant entries only; ")
            append("answer how-to / where-is questions ONLY from ")
            append("this map; never invent screens, buttons or ")
            append("settings that are not listed. Bottom tabs: ")
            append("Home, History, Regulars, Stats. Settings ")
            append("opens from Home. If a feature is not in this ")
            append("map, say you do not know where it is instead ")
            append("of guessing.):\n")
            matched?.let {
                append("- [").append(it.id).append("] ")
                append(it.english).append('\n')
            }
            related.forEach {
                append("- [").append(it.id).append("] ")
                append(it.promptLine).append('\n')
            }
        }.trimEnd()
    }

    fun promptBlock(full: Boolean = false): String = buildString {
        append("HisabNest feature map (answer how-to / where-is ")
        append("questions ONLY from this map; never invent screens, ")
        append("buttons or settings that are not listed. Bottom ")
        append("tabs: Home, History, Regulars, Stats. Settings ")
        append("opens from Home. If a feature is not in this map, ")
        append("say you do not know where it is instead of ")
        append("guessing.):\n")
        entries.forEach {
            append("- [").append(it.id).append("] ")
            append(if (full) it.english else it.promptLine).append('\n')
        }
    }.trimEnd()
}
