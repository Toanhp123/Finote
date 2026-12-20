package io.github.toanhp123.finote.architecture

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Group labels are sentence case. Only vi and en have letter case; ja and zh-rCN are skipped. */
class StringCaseTest {
    private val entry = Regex("""<string\s+name="([^"]+)"[^>]*>([^<]*)</string>""")

    @Test
    fun `no label is written in capitals`() {
        val shouty =
            listOf("values", "values-en").flatMap { dir ->
                entry.findAll(File("src/main/res/$dir/strings.xml").readText()).mapNotNull { match ->
                    val (key, value) = match.destructured
                    val letters = value.filter { it.isLetter() }
                    "$dir/$key".takeIf { letters.length >= 3 && letters.all { ch -> ch.isUpperCase() } }
                }
            }
        assertTrue("Labels written in capitals: $shouty", shouty.isEmpty())
    }
}
