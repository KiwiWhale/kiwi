@file:JvmName("Runner")

package io.github.kiwiwhale.kiwi.check

import io.github.kiwiwhale.kiwi.check.annotation.Cleanup
import io.github.kiwiwhale.kiwi.check.annotation.Setup
import io.github.kiwiwhale.kiwi.check.annotation.Skip
import io.github.kiwiwhale.kiwi.check.annotation.Test
import kotlinx.coroutines.runBlocking
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import kotlin.reflect.KClass
import kotlin.reflect.full.callSuspend
import kotlin.reflect.jvm.isAccessible
import kotlin.reflect.jvm.kotlinFunction
import kotlin.system.exitProcess

private class Options(val filter: String?, val quiet: Boolean, val trace: Boolean)

private class Found(val suite: String, val name: String, val skip: Boolean, val run: () -> Unit)

/**
 * Runs tests and ends the process. Arguments are directories of compiled tests (all of the class path's without any),
 * `--filter text`, `--quiet` to list failures only and `--trace` for whole stack traces.
 */
fun main(args: Array<String>) {
    val directories = ArrayList<File>()
    var filter: String? = null
    var index = 0
    while (index < args.size) {
        when (val argument = args[index]) {
            "--filter" -> filter = args.getOrNull(++index)
            "--quiet", "--trace" -> {}
            else -> argument.split(File.pathSeparatorChar).mapTo(directories, ::File)
        }
        index++
    }
    val options = Options(filter, "--quiet" in args, "--trace" in args)
    val found = discover(directories.ifEmpty { classDirectories() })
    exitProcess(if (execute(found, options)) 0 else 1)
}

/** Runs the tests of [classes], or every test without any. For a `main` of your own. */
fun runTests(vararg classes: KClass<*>) {
    val found = if (classes.isEmpty()) discover(classDirectories()) else classes.flatMap { testsOf(it.java) }
    exitProcess(if (execute(found, Options(null, quiet = false, trace = false))) 0 else 1)
}

/** Runs one suite, which is handy as `fun main() = pingTests.run()`. */
fun Suite.run() {
    exitProcess(if (execute(casesOf(this), Options(null, quiet = false, trace = false))) 0 else 1)
}

private fun classDirectories() =
    System.getProperty("java.class.path").split(File.pathSeparatorChar).map(::File).filter { it.isDirectory }

private fun discover(directories: List<File>): List<Found> {
    val loader = Thread.currentThread().contextClassLoader
    val names = directories.flatMap { root ->
        root.walk().filter { it.isFile && it.extension == "class" }
            .map { it.relativeTo(root).path.removeSuffix(".class").replace(File.separatorChar, '.') }
            .toList()
    }.distinct().sorted()
    return names.flatMap { name ->
        try {
            testsOf(Class.forName(name, false, loader))
        } catch (_: ClassNotFoundException) {
            emptyList()
        } catch (_: NoClassDefFoundError) {
            // Built against something that is not here, such as an optional module.
            emptyList()
        }
    }
}

private fun testsOf(type: Class<*>): List<Found> = suitesOf(type) + methodsOf(type)

private fun suitesOf(type: Class<*>): List<Found> = type.declaredFields
    .filter { Modifier.isStatic(it.modifiers) && it.type == Suite::class.java }
    .flatMap {
        it.isAccessible = true
        casesOf(it.get(null) as Suite)
    }

private fun casesOf(suite: Suite): List<Found> = suite.cases.map { case ->
    Found(suite.name, case.name, case.skip) {
        runBlocking {
            try {
                suite.setups.forEach { it() }
                case.body()
            } finally {
                suite.cleanups.forEach { it() }
            }
        }
    }
}

private fun methodsOf(type: Class<*>): List<Found> {
    if (Modifier.isAbstract(type.modifiers)) return emptyList()
    val methods = generateSequence(type) { it.superclass }.flatMap { it.declaredMethods.asSequence() }.toList()
    val tests = methods.filter { it.isAnnotationPresent(Test::class.java) }.sortedBy { it.name }
    val before = methods.filter { it.isAnnotationPresent(Setup::class.java) }
    val after = methods.filter { it.isAnnotationPresent(Cleanup::class.java) }
    val skipped = type.isAnnotationPresent(Skip::class.java)
    return tests.map { test ->
        Found(type.simpleName, test.name, skipped || test.isAnnotationPresent(Skip::class.java)) {
            // Each test gets an object of its own.
            val instance = instanceOf(type)
            try {
                before.forEach { call(it, instance) }
                call(test, instance)
            } finally {
                after.forEach { call(it, instance) }
            }
        }
    }
}

private fun instanceOf(type: Class<*>): Any {
    val single = type.declaredFields.firstOrNull { it.name == "INSTANCE" && Modifier.isStatic(it.modifiers) }
    if (single != null) return single.apply { isAccessible = true }.get(null)
    return type.getDeclaredConstructor().apply { isAccessible = true }.newInstance()
}

private fun call(method: Method, instance: Any) {
    val function = method.kotlinFunction
    if (function != null && function.isSuspend) {
        function.isAccessible = true
        runBlocking { function.callSuspend(instance) }
    } else {
        // Not inside runBlocking, so the function may start one itself.
        method.isAccessible = true
        method.invoke(instance)
    }
}

private fun execute(found: List<Found>, options: Options): Boolean {
    val wanted = found.filter { test -> options.filter?.let { "${test.suite}.${test.name}".contains(it, true) } != false }
    if (wanted.isEmpty()) {
        println(if (options.filter == null) "No tests found." else "No test matches \"${options.filter}\".")
        // Not a failure: with several modules, most have nothing that matches.
        return true
    }
    val color = "NO_COLOR" !in System.getenv() && System.getenv("TERM").let { it != null && it != "dumb" }
    fun paint(code: String, text: String) = if (color) "\u001B[${code}m$text\u001B[0m" else text

    val began = System.nanoTime()
    var passed = 0
    var skipped = 0
    val failed = ArrayList<String>()
    var heading: String? = null
    fun head(suite: String) {
        if (heading != suite) println(suite)
        heading = suite
    }
    for (test in wanted) {
        if (test.skip) {
            skipped++
            if (!options.quiet) {
                head(test.suite)
                println("  ${paint("33", "-")} ${test.name}")
            }
            continue
        }
        val start = System.nanoTime()
        var failure: Throwable? = null
        var logged = emptyList<String>()
        try {
            Quiet.during(onFailure = { logged = it }) {
                try {
                    test.run()
                } catch (e: InvocationTargetException) {
                    throw e.targetException
                }
            }
        } catch (e: Throwable) {
            failure = e
        }
        val millis = (System.nanoTime() - start) / 1_000_000
        if (failure == null) {
            passed++
            if (!options.quiet) {
                head(test.suite)
                println("  ${paint("32", "✓")} ${test.name} ${paint("90", "$millis ms")}")
            }
        } else {
            failed += "${test.suite}.${test.name}"
            head(test.suite)
            println("  ${paint("31", "✗")} ${test.name} ${paint("90", "$millis ms")}")
            println(describe(failure, options.trace).prependIndent("      "))
            logged.forEach { println(paint("90", it.prependIndent("      "))) }
        }
    }

    val seconds = (System.nanoTime() - began) / 100_000_000 / 10.0
    println()
    failed.forEach { println(paint("31", "FAILED $it")) }
    val summary = listOfNotNull(
        "$passed passed",
        failed.size.takeIf { it > 0 }?.let { "$it failed" },
        skipped.takeIf { it > 0 }?.let { "$it skipped" },
    ).joinToString(", ")
    println("$summary ($seconds s)")
    return failed.isEmpty()
}

/** The message and the lines that point at your code, without the runner's own. */
private fun describe(failure: Throwable, whole: Boolean): String {
    if (whole) return failure.stackTraceToString().trimEnd()
    val inner = listOf("java.", "jdk.", "kotlin.", "kotlinx.", "io.github.kiwiwhale.kiwi.check.")
    val head = if (failure is AssertionError) failure.message.orEmpty() else failure.toString()
    val frames = failure.stackTrace.filter { frame -> inner.none { frame.className.startsWith(it) } }.take(5)
    val cause = failure.cause?.takeIf { it !== failure && failure !is AssertionError }
    return buildString {
        append(head)
        frames.forEach { append("\nat ").append(it) }
        cause?.let { append("\ncaused by ").append(describe(it, false)) }
    }
}
