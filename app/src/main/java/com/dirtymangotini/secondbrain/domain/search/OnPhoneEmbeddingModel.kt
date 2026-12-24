package com.dirtymangotini.secondbrain.domain.search

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.Locale
import kotlin.math.sqrt

/** How the Search screen looks for notes. Keyword keeps the P1 full-text search. */
enum class SearchMode(val id: String, val label: String) {
    KEYWORD("keyword", "Keyword"),
    MEANING("meaning", "Meaning");

    companion object {
        fun fromId(id: String?): SearchMode =
            values().firstOrNull { it.id == id } ?: KEYWORD
    }
}

/** A small embedding model that runs fully on the phone. No model download, no network. */
interface EmbeddingModel {
    val id: String
    val dimensions: Int
    fun embed(text: String): FloatArray
}

/**
 * The bundled on-phone embedding model. It turns text into a fixed-size vector using
 * word features, character trigrams for small spelling differences, and a built-in
 * map of everyday meaning groups (for example garden / seeds / soil / rake). Notes and
 * queries go through the same model, so a query can match a note that shares meaning
 * even when it shares no words.
 *
 * It is a small deterministic feature-hashing model, not a neural network. It is fast,
 * private and works on every phone with no key and no download.
 */
object OnPhoneEmbeddingModel : EmbeddingModel {

    override val id: String = "second-brain-semantic-v1"
    override val dimensions: Int = 192

    private val WORD = Regex("""[\p{L}\p{N}]+""")

    /** Everyday meaning groups. Words in one group point at the same meaning vector. */
    private val GROUPS: List<Set<String>> = listOf(
        setOf("garden", "gardening", "gardeners", "plant", "plants", "planting", "seed", "seeds", "seedling", "seedlings", "soil", "compost", "rake", "shed", "bed", "beds", "vegetable", "vegetables", "onion", "onions", "flower", "flowers", "lawn", "mow", "mowing", "harvest", "greenhouse", "pot", "pots", "weed", "weeds", "spring", "tree", "trees", "shrub", "shrubs", "allotment"),
        setOf("money", "budget", "budgets", "cost", "costs", "price", "prices", "pay", "paid", "paying", "payment", "bill", "bills", "invoice", "invoices", "rent", "salary", "wage", "wages", "expense", "expenses", "saving", "savings", "bank", "loan", "loans", "mortgage", "tax", "taxes", "spend", "spent", "spending", "afford", "cheap", "expensive", "cash", "debt", "refund", "receipt", "receipts", "pension", "insurance", "subscription", "subscriptions"),
        setOf("car", "cars", "vehicle", "vehicles", "garage", "mechanic", "repair", "repairs", "drive", "driving", "driver", "fuel", "petrol", "diesel", "tyre", "tyres", "tire", "tires", "mot", "mileage", "van", "bike", "motorcycle", "parking", "traffic", "commute", "commuting", "license", "licence", "breakdown", "servicing"),
        setOf("home", "house", "flat", "apartment", "kitchen", "bathroom", "bedroom", "roof", "door", "doors", "window", "windows", "wall", "walls", "floor", "floors", "garden", "shed", "furniture", "sofà", "sofa", "table", "chair", "paint", "painting", "decorate", "decorating", "renovation", "landlord", "tenant", "lease", "moving", "move", "moved", "boxes", "packing", "removals", "address", "neighbour", "neighbor", "neighbours", "neighbors"),
        setOf("doctor", "doctors", "physician", "clinic", "hospital", "appointment", "appointments", "medical", "medicine", "medication", "prescription", "prescriptions", "dentist", "dental", "nurse", "surgery", "checkup", "health", "healthy", "sick", "illness", "pain", "symptom", "symptoms", "tablet", "tablets", "pill", "pills", "vaccine", "vaccination", "blood", "test", "tests", "therapy", "therapist", "mental", "anxiety", "sleep", "diet", "exercise"),
        setOf("food", "cook", "cooking", "recipe", "recipes", "dinner", "lunch", "breakfast", "supper", "meal", "meals", "eat", "eating", "grocery", "groceries", "supermarket", "shop", "shopping", "kitchen", "fridge", "freezer", "milk", "bread", "eggs", "cheese", "vegetables", "fruit", "onion", "onions", "pasta", "rice", "soup", "bake", "baking", "cake", "restaurant", "takeaway", "menu"),
        setOf("work", "job", "jobs", "office", "meeting", "meetings", "project", "projects", "deadline", "deadlines", "client", "clients", "boss", "manager", "colleague", "colleagues", "team", "email", "emails", "report", "reports", "presentation", "interview", "career", "promotion", "contract", "shift", "overtime", "holiday", "leave", "resign", "apply", "application", "cv", "resume", "salary"),
        setOf("travel", "trip", "trips", "flight", "flights", "fly", "flying", "hotel", "hotels", "holiday", "holidays", "vacation", "passport", "luggage", "suitcase", "train", "airport", "boarding", "ticket", "tickets", "booking", "booked", "destination", "abroad", "visa", "cruise", "tour", "tourist", "map", "itinerary", "pack", "packing"),
        setOf("study", "course", "courses", "book", "books", "read", "reading", "exam", "exams", "revision", "revise", "learn", "learning", "school", "university", "college", "class", "classes", "lecture", "notes", "homework", "assignment", "essay", "degree", "teacher", "student", "lesson", "lessons", "practice", "test", "study", "library", "chapter"),
        setOf("fitness", "gym", "run", "running", "jog", "jogging", "exercise", "workout", "walk", "walking", "sport", "sports", "football", "soccer", "swim", "swimming", "bike", "cycling", "yoga", "weights", "training", "coach", "match", "race", "marathon", "steps", "stretch", "injury", "muscle", "cardio"),
        setOf("shopping", "buy", "bought", "buying", "purchase", "purchased", "order", "ordered", "shop", "shopping", "store", "amazon", "delivery", "parcel", "parcels", "price", "prices", "cart", "basket", "refund", "return", "returns", "size", "sale", "discount", "voucher", "gift", "gifts", "present", "presents", "clothes", "shoes", "jacket"),
        setOf("family", "mum", "mom", "mother", "dad", "father", "parent", "parents", "brother", "sister", "sibling", "son", "daughter", "child", "children", "kids", "baby", "birthday", "birthdays", "anniversary", "wedding", "party", "christmas", "grandma", "grandad", "grandparents", "cousin", "aunt", "uncle", "family", "relative", "relatives", "visit", "visiting", "call", "calling"),
        setOf("pet", "pets", "dog", "dogs", "cat", "cats", "vet", "veterinary", "walk", "walking", "feed", "feeding", "puppy", "kitten", "animal", "animals", "bird", "fish", "litter", "grooming", "vaccination", "leash", "collar", "treats", "fur"),
        setOf("tech", "computer", "laptop", "desktop", "phone", "phones", "mobile", "tablet", "app", "apps", "software", "hardware", "password", "passwords", "wifi", "internet", "broadband", "backup", "backups", "data", "code", "coding", "email", "account", "accounts", "login", "website", "server", "cloud", "update", "updates", "install", "printer", "printer", "charger", "charging", "battery", "screen", "keyboard", "mouse"),
        setOf("time", "today", "tomorrow", "yesterday", "week", "weekly", "weekend", "month", "monthly", "year", "monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday", "morning", "afternoon", "evening", "night", "tonight", "appointment", "appointments", "deadline", "deadlines", "meeting", "meetings", "schedule", "calendar", "diary", "later", "soon", "early", "late", "birthday", "anniversary"),
        setOf("communicate", "call", "calling", "phone", "ring", "contact", "message", "messages", "text", "texting", "email", "emails", "reply", "replying", "send", "sending", "talk", "talking", "speak", "speaking", "chat", "whatsapp", "letter", "letters", "ask", "answer", "question", "questions", "tell", "discuss", "conversation"),
        setOf("write", "writing", "written", "draft", "drafts", "blog", "blogs", "article", "articles", "letter", "journal", "diary", "story", "stories", "poem", "poems", "essay", "notes", "notebook", "pen", "paper", "publish", "edit", "editing", "outline", "chapter", "book"),
        setOf("ideas", "idea", "ideas", "plan", "plans", "planning", "goal", "goals", "wish", "wishes", "dream", "dreams", "thought", "thoughts", "brainstorm", "brainstorming", "inspiration", "project", "projects", "task", "tasks", "todo", "checklist", "deadline", "priority", "focus", "decision", "decide", "option", "options"),
        setOf("cleaning", "clean", "cleaning", "tidy", "tidying", "wash", "washing", "laundry", "dishes", "vacuum", "vacuuming", "dust", "dusting", "bin", "bins", "rubbish", "trash", "recycling", "organise", "organize", "declutter", "chores", "iron", "ironing", "scrub", "mop", "hoover"),
        setOf("weather", "weather", "rain", "raining", "rainy", "sun", "sunny", "cloud", "cloudy", "wind", "windy", "storm", "snow", "snowing", "cold", "hot", "warm", "forecast", "umbrella", "coat", "temperature", "heat", "frost", "ice", "wet", "dry"),
        setOf("entertainment", "film", "films", "movie", "movies", "cinema", "show", "series", "tv", "television", "watch", "watching", "music", "song", "songs", "album", "band", "concert", "gig", "play", "game", "games", "gaming", "read", "book", "books", "podcast", "theatre", "theater", "ticket", "tickets"),
        setOf("legal", "legal", "law", "lawyer", "solicitor", "court", "contract", "contracts", "agreement", "document", "documents", "sign", "signed", "signature", "deadline", "form", "forms", "passport", "licence", "license", "will", "insurance", "claim", "policy", "tax", "taxes", "council", "permit"),
        setOf("sleep", "sleep", "sleeping", "slept", "bed", "bedtime", "nap", "rest", "resting", "tired", "wake", "waking", "alarm", "dream", "dreams", "insomnia", "pillow", "blanket", "quiet", "relax", "relaxing", "meditate", "meditation"),
        setOf("fix", "fix", "fixing", "broken", "break", "repair", "repairs", "mend", "service", "servicing", "maintenance", "replace", "replacement", "spare", "part", "parts", "tool", "tools", "screwdriver", "hammer", "drill", "wrench", "tape", "glue", "leak", "leaking", "fault", "faulty"),
        setOf("celebrate", "party", "celebrate", "celebration", "birthday", "birthdays", "wedding", "anniversary", "christmas", "easter", "holiday", "holidays", "gift", "gifts", "present", "presents", "card", "cards", "cake", "decorations", "guest", "guests", "invite", "invitation", "dinner", "toast", "surprise")
    )

    private val wordToGroups: Map<String, IntArray> = buildMap {
        val map = HashMap<String, MutableList<Int>>()
        GROUPS.forEachIndexed { index, words ->
            for (word in words) {
                map.getOrPut(normalize(word)) { ArrayList() }.add(index)
            }
        }
        map.forEach { (word, list) -> put(word, list.distinct().toIntArray()) }
    }

    override fun embed(text: String): FloatArray {
        val vector = FloatArray(dimensions)
        val tokens = WORD.findAll(text.lowercase(Locale.ROOT)).map { it.value }.toList()
        if (tokens.isEmpty()) return vector
        var features = 0
        for (raw in tokens) {
            val token = normalize(raw)
            if (token.isEmpty()) continue
            addHashed(vector, "w:$token", 1.0f)
            features++
            val groups = wordToGroups[token]
            if (groups != null) {
                for (group in groups) {
                    addHashed(vector, "c:$group", 1.35f)
                    addHashed(vector, "c:$group:ctx", 0.45f)
                }
            }
            // Character trigrams soften small spelling differences without a true spell checker.
            if (token.length >= 4) {
                for (i in 0..token.length - 3) {
                    addHashed(vector, "tg:${token.substring(i, i + 3)}", 0.18f)
                }
            }
        }
        if (features == 0) return vector
        var norm = 0f
        for (value in vector) norm += value * value
        val length = sqrt(norm)
        if (length > 1e-6f) {
            for (i in vector.indices) vector[i] /= length
        }
        return vector
    }

    /** Text used for one note. The title counts twice and tags count as words. */
    fun noteText(title: String, body: String, tags: List<String>): String =
        "$title\n$title\n$body\n${tags.joinToString(" ")}"

    private fun normalize(raw: String): String {
        var word = raw.lowercase(Locale.ROOT)
        if (word.length > 4 && word.endsWith("ies")) return word.dropLast(3) + "y"
        if (word.length > 4 && (word.endsWith("ches") || word.endsWith("shes") || word.endsWith("xes") || word.endsWith("ses"))) {
            return word.dropLast(2)
        }
        if (word.length > 3 && word.endsWith("s") && !word.endsWith("ss") && !word.endsWith("us") && !word.endsWith("is")) {
            word = word.dropLast(1)
        }
        return word
    }

    private fun addHashed(vector: FloatArray, feature: String, weight: Float) {
        val hash = fnv1a64(feature)
        val bucket = ((hash ushr 1) % dimensions).toInt()
        val sign = if ((hash and 1L) == 0L) 1f else -1f
        vector[bucket] += sign * weight
    }

    private fun fnv1a64(text: String): Long {
        var hash = -3750763034362895579L // 0xcbf29ce484222325
        for (char in text) {
            hash = hash xor char.code.toLong()
            hash *= 1099511628211L // 0x100000001b3
        }
        return hash
    }
}

/** Vector storage and comparison helpers for the on-phone meaning index. */
object EmbeddingCodec {

    fun encode(vector: FloatArray): ByteArray {
        val buffer = ByteBuffer.allocate(vector.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        for (value in vector) buffer.putFloat(value)
        return buffer.array()
    }

    fun decode(bytes: ByteArray): FloatArray {
        if (bytes.size % 4 != 0) return FloatArray(0)
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val out = FloatArray(bytes.size / 4)
        for (i in out.indices) out[i] = buffer.getFloat()
        return out
    }

    fun cosine(a: FloatArray, b: FloatArray): Float {
        if (a.isEmpty() || a.size != b.size) return 0f
        var dot = 0f
        var na = 0f
        var nb = 0f
        for (i in a.indices) {
            dot += a[i] * b[i]
            na += a[i] * a[i]
            nb += b[i] * b[i]
        }
        val length = sqrt(na) * sqrt(nb)
        return if (length <= 1e-6f) 0f else dot / length
    }

    /** Small stable fingerprint of the model and note text. A mismatch means reindex. */
    fun contentHash(modelId: String, text: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest((modelId + "\u0000" + text).toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
