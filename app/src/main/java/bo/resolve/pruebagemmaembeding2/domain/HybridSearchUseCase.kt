package bo.resolve.pruebagemmaembeding2.domain

import bo.resolve.pruebagemmaembeding2.ai.OnDeviceAiEngine
import bo.resolve.pruebagemmaembeding2.data.GalleryDao
import bo.resolve.pruebagemmaembeding2.data.MediaEntity
import bo.resolve.pruebagemmaembeding2.data.VectorMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SearchMatch(
    val media: MediaEntity,
    val score: Float,
    val semanticScore: Float,
    val matchedLexically: Boolean
)

/**
 * Búsqueda híbrida 100% offline: combina coincidencia léxica FTS4 (OCR, etiquetas, nombre)
 * con similitud semántica vectorial de EmbeddingGemma 2 (MRL 256d).
 */
class HybridSearchUseCase(
    private val dao: GalleryDao,
    private val aiEngine: OnDeviceAiEngine
) {

    companion object {
        private const val SEMANTIC_WEIGHT = 0.65f
        private const val LEXICAL_BOOST = 0.35f
        private const val MIN_SCORE_THRESHOLD = 0.24f

        internal fun buildFtsQuery(rawQuery: String): String {
            return rawQuery
                .replace(Regex("[^\\p{L}\\p{Nd}\\s]"), " ")
                .trim()
                .split(Regex("\\s+"))
                .filter { it.isNotBlank() }
                .joinToString(" OR ") { "$it*" }
        }
    }

    suspend fun search(rawQuery: String): List<SearchMatch> = withContext(Dispatchers.Default) {
        val cleanQuery = rawQuery.trim()
        if (cleanQuery.isEmpty()) return@withContext emptyList()

        val ftsQuery = buildFtsQuery(cleanQuery)
        val lexicalMatches = if (ftsQuery.isNotEmpty()) {
            runCatching { dao.searchByFts(ftsQuery).map { it.mediaStoreId }.toSet() }
                .getOrDefault(emptySet())
        } else {
            emptySet()
        }

        val queryVector = aiEngine.encodeTextWithGemma(cleanQuery)
        val allMedia = dao.getAllMediaSnapshot()

        allMedia.mapNotNull { media ->
            val mediaVec = VectorMath.bytesToFloatArray(media.imageEmbedding)
            val semanticScore = VectorMath.cosineSimilarity(queryVector, mediaVec)
            val isLexical = media.mediaStoreId in lexicalMatches
            val lexicalBoost = if (isLexical) LEXICAL_BOOST else 0f
            val totalScore = (SEMANTIC_WEIGHT * semanticScore) + lexicalBoost

            if (totalScore >= MIN_SCORE_THRESHOLD || isLexical) {
                SearchMatch(
                    media = media,
                    score = totalScore,
                    semanticScore = semanticScore,
                    matchedLexically = isLexical
                )
            } else {
                null
            }
        }.sortedByDescending { it.score }
    }
}
