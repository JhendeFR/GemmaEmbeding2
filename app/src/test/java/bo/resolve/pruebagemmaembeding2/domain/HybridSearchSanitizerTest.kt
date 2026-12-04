package bo.resolve.pruebagemmaembeding2.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class HybridSearchSanitizerTest {

    @Test
    fun buildFtsQueryStripsOperatorsAndPreservesAccentedWords() {
        val query = HybridSearchSanitizerTestHelper.build("  café, recibo: #123! ")
        assertEquals("café* OR recibo* OR 123*", query)
    }

    @Test
    fun buildFtsQueryReturnsEmptyForPunctuationOnly() {
        assertEquals("", HybridSearchSanitizerTestHelper.build("... --- !!!"))
    }
}

private object HybridSearchSanitizerTestHelper {
    fun build(raw: String): String = HybridSearchUseCase.buildFtsQuery(raw)
}
