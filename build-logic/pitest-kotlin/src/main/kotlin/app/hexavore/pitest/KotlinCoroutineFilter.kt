package app.hexavore.pitest

import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.AbstractInsnNode
import org.objectweb.asm.tree.FieldInsnNode
import org.objectweb.asm.tree.JumpInsnNode
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.VarInsnNode
import org.pitest.bytecode.analysis.ClassTree
import org.pitest.bytecode.analysis.MethodTree
import org.pitest.mutationtest.build.InterceptorParameters
import org.pitest.mutationtest.build.InterceptorType
import org.pitest.mutationtest.build.MutationInterceptor
import org.pitest.mutationtest.build.MutationInterceptorFactory
import org.pitest.mutationtest.engine.Mutater
import org.pitest.mutationtest.engine.MutationDetails
import org.pitest.plugin.Feature

/**
 * Retire les mutants que PIT pose sur la mecanique qu'un `suspend fun` genere.
 *
 * Le compilateur ajoute a chaque fonction suspendue un prologue (reprendre ou creer la
 * continuation) et, apres chaque appel suspendu, un `if (resultat === COROUTINE_SUSPENDED)
 * return COROUTINE_SUSPENDED`. Ni l'un ni l'autre n'est du code ecrit : les muter
 * produit des mutants qu'aucun test ne peut tuer (le faux en memoire ne suspend jamais)
 * ou qui bloquent jusqu'au delai. Le `return Unit` final d'une coroutine est dans le
 * meme cas.
 */
class KotlinCoroutineFilter : MutationInterceptor {
    private var tree: ClassTree? = null

    override fun type(): InterceptorType = InterceptorType.FILTER

    override fun begin(clazz: ClassTree) {
        tree = clazz
    }

    override fun intercept(mutations: Collection<MutationDetails>, mutater: Mutater): Collection<MutationDetails> {
        val clazz = tree ?: return mutations
        return mutations.filterNot { mutation ->
            clazz.method(mutation.id.location).map { it.isMachinery(mutation.instructionIndex) }.orElse(false)
        }
    }

    override fun end() {
        tree = null
    }
}

class KotlinCoroutineFilterFactory : MutationInterceptorFactory {
    override fun description(): String = "Kotlin coroutine machinery filter"

    override fun provides(): Feature = Feature
        .named("FKOTLINCOROUTINES")
        .withOnByDefault(true)
        .withDescription("Filters mutations in the code Kotlin generates for suspend functions")

    override fun createInterceptor(params: InterceptorParameters): MutationInterceptor = KotlinCoroutineFilter()
}

internal fun MethodTree.isMachinery(index: Int): Boolean {
    val instructions = instructions()
    val marker = instructions.indexOfFirst { it.isSuspendedMarker() }
    if (marker < 0) return false
    // Une fonction a etats range le marqueur dans une variable des le prologue. Une
    // fonction dont le seul appel suspendu est le dernier le compare sur place.
    val stored = (instructions.drop(marker + 1).firstOrNull { it.opcode >= 0 } as? VarInsnNode)
        ?.takeIf { it.opcode == Opcodes.ASTORE }
        ?.`var`

    val isSuspended = { node: AbstractInsnNode? -> node.isSuspendedMarker() || (stored != null && node.loads(stored)) }
    val isSuspendedCheck = { at: Int ->
        at > 0 &&
            instruction(at).let { it is JumpInsnNode && it.opcode in REFERENCE_COMPARISONS } &&
            isSuspended(realInstructionBefore(at))
    }

    val mutated = instruction(index)
    val before = realInstructionBefore(index)
    return when {
        // Le prologue, avant que la fonction ne lise son etat.
        stored != null && index < marker -> true
        // if (resultat === COROUTINE_SUSPENDED) return COROUTINE_SUSPENDED
        isSuspendedCheck(index) -> true
        mutated.opcode == Opcodes.ARETURN ->
            isSuspended(before) || before.isUnit() || isSuspendedCheck(instructions.indexOf(before))
        else -> false
    }
}

private fun AbstractInsnNode?.isSuspendedMarker(): Boolean = this is MethodInsnNode &&
    owner == "kotlin/coroutines/intrinsics/IntrinsicsKt" &&
    name == "getCOROUTINE_SUSPENDED"

private fun AbstractInsnNode?.loads(local: Int): Boolean =
    this is VarInsnNode && opcode == Opcodes.ALOAD && `var` == local

private fun AbstractInsnNode?.isUnit(): Boolean = this is FieldInsnNode &&
    opcode == Opcodes.GETSTATIC &&
    owner == "kotlin/Unit" &&
    name == "INSTANCE"

private val REFERENCE_COMPARISONS = setOf(Opcodes.IF_ACMPEQ, Opcodes.IF_ACMPNE)
