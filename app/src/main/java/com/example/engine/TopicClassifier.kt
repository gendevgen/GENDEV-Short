package com.example.engine

import com.example.data.ShortCategory

object TopicClassifier {

    private val categoryKeywords: List<Pair<ShortCategory, List<String>>> = listOf(
        ShortCategory.CODING to listOf(
            "coding", "kode", "program", "developer", "kotlin", "python", "java",
            "javascript", "rust", "tauri", "flutter", "android", "html", "css",
            "api", "github", "ai ", "bug", "sql", "linux", "server", "tutorial app",
        ),
        ShortCategory.BISNIS to listOf(
            "bisnis", "uang", "cuan", "jualan", "marketing", "invest", "saham",
            "crypto", "modal", "omzet", "profit", "startup", "umkm", "finance",
            "gaji", "nabung", "ekonomi", "passive income",
        ),
        ShortCategory.PRODUKTIVITAS to listOf(
            "produktif", "produktivitas", "habit", "kebiasaan", "fokus", "disiplin",
            "waktu", "todo", "notion", "mindset", "rutinitas", "belajar cepat",
            "manajemen", "goal", "target", "deep work",
        ),
        ShortCategory.KESEHATAN to listOf(
            "sehat", "kesehatan", "olahraga", "gym", "workout", "tidur", "diet",
            "nutrisi", "vitamin", "dokter", "napas", "mental", "lari", "kalori",
        ),
        ShortCategory.BELAJAR to listOf(
            "belajar", "edukasi", "pengetahuan", "sejarah", "sains", "fakta",
            "bahasa", "english", "inggris", "matematika", "fisika", "kuliah",
            "sekolah", "buku", "review buku", "ilmu", "explained", "how to",
        ),
        ShortCategory.TIPS to listOf(
            "tips", "trik", "hack", "cara ", "tutorial", "rahasia", "panduan",
            "solusi", "lifehack", "rekomendasi",
        ),
        ShortCategory.LUCU to listOf(
            "lucu", "ngakak", "komedi", "kocak", "meme", "receh", "humor",
            "gokil", "prank", "funny", "comedy", "ketawa", "lawak", "parodi",
            "standup", "shitpost", "kucing lucu", "fails",
        ),
    )

    fun classify(title: String, url: String = "", forceFunnyIfBreak: Boolean = false): ShortCategory {
        val text = "${title.lowercase()} ${url.lowercase()}"
        if (url.lowercase().contains("/hashtag/shortslucu") || url.lowercase().contains("/hashtag/lucu")) {
            return ShortCategory.LUCU
        }
        for ((category, keywords) in categoryKeywords) {
            if (keywords.any { text.contains(it) }) {
                return category
            }
        }
        return if (forceFunnyIfBreak) ShortCategory.LUCU else ShortCategory.UMUM
    }

    fun fromStoredName(name: String): ShortCategory =
        runCatching { ShortCategory.valueOf(name) }.getOrDefault(ShortCategory.UMUM)
}
