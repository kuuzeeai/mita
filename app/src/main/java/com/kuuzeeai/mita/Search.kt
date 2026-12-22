package com.kuuzeeai.mita

import java.text.Normalizer

/** Un anime con su nombre ya preparado (sin tildes, sin símbolos) para buscar rápido. */
class SearchEntry(val anime: Anime) {
    val norm: String = normalizeForSearch(anime.nombre)
    val compact: String = norm.replace(" ", "")
    val tokens: List<String> = norm.split(' ').filter { it.isNotEmpty() }
    val initials: String = tokens.joinToString("") { it.take(1) }
}

/** Resultado de buscar: lista ordenada de más cercano a menos cercano. */
class SearchResult(
    val animes: List<Anime>,
    /** true si hay al menos una coincidencia buena; false si solo se muestran "los más cercanos". */
    val good: Boolean,
    val bestScore: Float
)

private val MARKS = Regex("\\p{M}+")
private val SPACES = Regex(" +")

/** Minúsculas, sin tildes y con cualquier símbolo convertido en espacio. */
fun normalizeForSearch(text: String): String {
    val plain = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD).replace(MARKS, "")
    val sb = StringBuilder(plain.length)
    for (c in plain) sb.append(if (c.isLetterOrDigit()) c else ' ')
    return sb.toString().trim().replace(SPACES, " ")
}

/** Distancia de edición (inserciones, borrados, cambios y letras intercambiadas). */
private fun editDistance(a: String, b: String): Int {
    if (a == b) return 0
    if (a.isEmpty()) return b.length
    if (b.isEmpty()) return a.length
    var prev2 = IntArray(b.length + 1)
    var prev = IntArray(b.length + 1) { it }
    var cur = IntArray(b.length + 1)
    for (i in 1..a.length) {
        cur[0] = i
        for (j in 1..b.length) {
            val cost = if (a[i - 1] == b[j - 1]) 0 else 1
            var v = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + cost)
            if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                v = minOf(v, prev2[j - 2] + 1)
            }
            cur[j] = v
        }
        val t = prev2
        prev2 = prev
        prev = cur
        cur = t
    }
    return prev[b.length]
}

private fun similarity(a: String, b: String): Float {
    val m = maxOf(a.length, b.length)
    return if (m == 0) 1f else 1f - editDistance(a, b).toFloat() / m
}

/** Cuántos errores se perdonan según el largo de la palabra. */
private fun allowedErrors(length: Int): Int = when {
    length <= 3 -> 0
    length <= 5 -> 1
    length <= 8 -> 2
    else -> 3
}

private fun isSubsequence(query: String, text: String): Boolean {
    var i = 0
    for (c in text) {
        if (i < query.length && query[i] == c) i++
    }
    return i == query.length
}

private fun tokenScore(qt: String, entry: SearchEntry): Float {
    var best = 0f
    for (nt in entry.tokens) {
        var s = 0f
        if (qt == nt) {
            s = 1f
        } else if (nt.startsWith(qt)) {
            s = if (qt.length >= 2) 0.92f else 0.8f
        } else if (qt.length >= 3 && nt.contains(qt)) {
            s = 0.78f
        } else {
            val allowed = allowedErrors(qt.length)
            if (allowed > 0) {
                val d = editDistance(qt, nt)
                if (d <= allowed) {
                    s = maxOf(s, (1f - d.toFloat() / maxOf(qt.length, nt.length)) * 0.85f)
                }
                val prefix = nt.take(qt.length)
                val dp = editDistance(qt, prefix)
                if (dp <= allowed) {
                    s = maxOf(s, (1f - dp.toFloat() / qt.length) * 0.8f)
                }
            }
            if (s == 0f && qt.length >= 3 && qt[0] == nt[0] && isSubsequence(qt, nt)) s = 0.55f
        }
        if (s > best) best = s
    }
    if (best < 0.7f && qt.length >= 3 && entry.compact.contains(qt)) best = 0.7f
    return best
}

private fun scoreOf(queryNorm: String, entry: SearchEntry): Float {
    val qc = queryNorm.replace(" ", "")
    if (qc.isEmpty()) return 0f
    val qTokens = queryNorm.split(' ').filter { it.isNotEmpty() }

    // 1) Palabra por palabra (tolera errores, palabras a medias y orden distinto).
    val totalLen = qTokens.sumOf { it.length }
    var tokenSum = 0f
    for (t in qTokens) tokenSum += tokenScore(t, entry) * t.length
    val tokenS = tokenSum / totalLen

    // 2) Texto completo sin espacios (tolera espacios mal puestos: "onepiece", "dragon ball z").
    var whole = 0f
    val compact = entry.compact
    if (compact == qc) {
        whole = 1f
    } else if (compact.startsWith(qc)) {
        whole = 0.97f
    } else if (qc.length >= 2 && compact.contains(qc)) {
        whole = 0.88f
    } else {
        if (qc.length >= 4) {
            val s1 = similarity(qc, compact)
            if (s1 >= 0.6f) whole = maxOf(whole, s1 * 0.9f)
            val s2 = similarity(qc, compact.take(qc.length))
            if (s2 >= 0.7f) whole = maxOf(whole, s2 * 0.85f)
        }
        if (qc.length in 2..6 && entry.initials.startsWith(qc)) whole = maxOf(whole, 0.8f)
    }

    // Prefiere nombres de largo parecido a lo escrito ("naruto" antes que "naruto shippuden").
    val lengthFactor = 0.9f + 0.1f * (minOf(qc.length, compact.length).toFloat() / maxOf(qc.length, compact.length))
    // Piso: aunque nada coincida, siempre hay un orden por parecido.
    val floor = similarity(qc, compact) * 0.4f
    return maxOf(maxOf(tokenS, whole) * lengthFactor, floor)
}

private const val GOOD_SCORE = 0.5f
private const val MIN_CLOSEST = 6

/**
 * Busca de forma flexible: no importan mayúsculas, tildes, símbolos, espacios ni algunas
 * letras mal escritas. Siempre devuelve algo: si nada coincide bien, los más cercanos.
 */
fun searchAnimes(entries: List<SearchEntry>, query: String): SearchResult {
    val q = normalizeForSearch(query)
    if (q.isEmpty() || entries.isEmpty()) {
        return SearchResult(entries.map { it.anime }, true, 1f)
    }
    val scored = entries.map { it to scoreOf(q, it) }.sortedByDescending { it.second }
    val best = scored.first().second
    val good = scored.filter { it.second >= GOOD_SCORE }
    return if (good.isNotEmpty()) {
        SearchResult(good.map { it.first.anime }, true, best)
    } else {
        SearchResult(scored.take(MIN_CLOSEST).map { it.first.anime }, false, best)
    }
}
