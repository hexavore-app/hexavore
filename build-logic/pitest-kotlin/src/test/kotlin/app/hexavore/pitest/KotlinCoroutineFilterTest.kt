package app.hexavore.pitest

import kotlinx.coroutines.yield
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.pitest.bytecode.analysis.ClassTree
import org.pitest.classinfo.ClassName
import org.pitest.classpath.ClassloaderByteArraySource
import org.pitest.mutationtest.engine.MutationDetails
import org.pitest.mutationtest.engine.gregor.GregorMutater
import org.pitest.mutationtest.engine.gregor.config.Mutator

/** Le filtre retire la mecanique des coroutines, et rien de ce qui a ete ecrit. */
internal class KotlinCoroutineFilterTest {
    @Test
    fun `dans une fonction suspendue, seul le code ecrit garde ses mutants`() {
        val (before, after) = filter(Sample::class.java, "doubled")

        assertTrue(before.size > after.size, "la mecanique portait des mutants")
        assertEquals(1, after.count { "negated conditional" in it.description }, "le seul if ecrit est `a > 0`")
        assertEquals(1, after.count { "boundary" in it.description })
        assertEquals(1, after.count { "multiplication" in it.description })
    }

    @Test
    fun `un dernier appel suspendu qui rend Unit n'est que mecanique`() {
        // Ni etat ni prologue : le marqueur se compare sur place, puis Unit est rendu.
        val (before, after) = filter(Sample::class.java, "notify")

        assertTrue(before.isNotEmpty())
        assertEquals(emptyList<MutationDetails>(), after)
    }

    @Test
    fun `une fonction ordinaire n'est pas touchee`() {
        val (before, after) = filter(Sample::class.java, "plain")

        assertTrue(before.isNotEmpty())
        assertEquals(before, after)
    }

    private fun filter(type: Class<*>, method: String): Pair<List<MutationDetails>, List<MutationDetails>> {
        val source = ClassloaderByteArraySource.fromContext()
        val mutater = GregorMutater(source, { it.name == method }, Mutator.newDefaults())
        val name = ClassName.fromClass(type)
        val all = mutater.findMutations(name)

        val filter = KotlinCoroutineFilter()
        filter.begin(ClassTree.fromBytes(source.getBytes(name.asJavaName()).get()))
        val kept = filter.intercept(all, mutater).toList()
        filter.end()
        return all to kept
    }
}

internal interface Port {
    suspend fun read(): Int

    suspend fun send(value: Int)
}

internal class Sample(private val port: Port) {
    suspend fun doubled(): Int {
        val a = port.read()
        yield()
        return if (a > 0) a * 2 else 0
    }

    suspend fun notify(value: Int) {
        port.send(value)
    }

    fun plain(x: Int): Int = if (x > 0) x else 0
}
