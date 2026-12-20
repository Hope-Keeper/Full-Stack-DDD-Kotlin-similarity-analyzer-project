package io.github.bookresolver.bootstrap

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.asm.AnnotationVisitor
import org.springframework.asm.ClassReader
import org.springframework.asm.ClassVisitor
import org.springframework.asm.ClassWriter
import org.springframework.asm.FieldVisitor
import org.springframework.asm.MethodVisitor
import org.springframework.asm.Opcodes
import org.springframework.asm.Type
import org.springframework.asm.TypePath
import org.w3c.dom.Element
import java.nio.file.Files
import java.nio.file.Path
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.io.path.readText

public class ArchitectureTest {
    private val root: Path = Path.of(System.getProperty("projectRoot"))
    private val namespace: String = "io.github.bookresolver"
    private val modules: Map<String, Set<String>> = linkedMapOf(
        "domain" to emptySet(),
        "application" to setOf("domain"),
        "adapters/mongodb" to setOf("application"),
        "adapters/rest" to setOf("application"),
        "adapters/scheduler" to setOf("application"),
        "bootstrap" to setOf("adapters-rest", "adapters-mongodb", "adapters-scheduler"),
    )
    private val classes: Map<String, List<CompiledClass>> by lazy {
        modules.keys.associateWith { module ->
            val directory = root.resolve("$module/target/classes/${namespace.replace('.', '/')}")
            assertTrue(Files.isDirectory(directory), "Missing compiled production module: $directory")
            Files.walk(directory).use { paths ->
                paths.filter { it.toString().endsWith(".class") }.map { inspect(Files.readAllBytes(it)) }.toList()
                    .also { assertFalse(it.isEmpty(), "No production classes inspected in $module") }
            }
        }
    }

    @Test public fun `core bytecode depends only on the standard library and inward packages`() {
        for (module in listOf("domain", "application")) {
            val allowed = listOf("java", "kotlin", "org.jetbrains.annotations", "$namespace.domain") +
                if (module == "application") listOf("$namespace.application") else emptyList()
            assertDependencies(classes.getValue(module), "Core must remain framework-free") { dependency ->
                allowed.any { dependency.inPackage(it) }
            }
        }
    }

    @Test public fun `ports do not depend on application implementations`() {
        assertDependencies(classes.getValue("application").filter { it.name.inPackage("$namespace.application.port") },
            "Ports must not depend on services") { !it.inPackage("$namespace.application.service") }
    }

    @Test public fun `inbound adapters invoke input ports instead of repositories or services`() {
        val inbound = classes.getValue("adapters/rest").filter { it.name.inPackage("$namespace.adapters.rest.controller") } +
            classes.getValue("adapters/scheduler")
        assertDependencies(inbound, "Controllers and scheduling must enter through input ports") {
            !it.inPackage("$namespace.application.service") && !it.inPackage("$namespace.application.port.output")
        }
    }

    @Test public fun `persistence adapter does not invoke use cases or application services`() {
        assertDependencies(classes.getValue("adapters/mongodb"), "Persistence must implement outbound ports") {
            !it.inPackage("$namespace.application.port.input") && !it.inPackage("$namespace.application.service")
        }
    }

    @Test public fun `adapters remain independent and cannot depend on the composition root`() {
        for (module in modules.keys.filter { it.startsWith("adapters/") }) {
            val ownPackage = "$namespace.${module.replace('/', '.')}"
            assertDependencies(classes.getValue(module), "Adapters must not couple to other adapters or bootstrap") {
                !it.inPackage(namespace) || it.inPackage(ownPackage) ||
                    it.inPackage("$namespace.domain") || it.inPackage("$namespace.application")
            }
        }
    }

    @Test public fun `MongoDB and Spring Data types stay inside the persistence adapter`() {
        val outsideMongo = classes.filterKeys { it != "adapters/mongodb" }.values.flatten()
        assertDependencies(outsideMongo, "Database technology must not escape its adapter") {
            !it.inPackage("org.springframework.data") && !it.inPackage("com.mongodb") && !it.inPackage("org.bson")
        }
    }

    @Test public fun `input use cases are explicit single-operation fun interfaces`() {
        val directory = root.resolve("application/src/main/kotlin/io/github/bookresolver/application/port/input")
        val declaration = Regex("\\bpublic\\s+fun\\s+interface\\s+([A-Za-z_][A-Za-z_0-9]*UseCase)\\b")
        val ports = Files.list(directory).use { files ->
            files.filter { it.toString().endsWith("UseCase.kt") }.toList()
        }
        assertFalse(ports.isEmpty(), "No input use cases found")
        for (file in ports) {
            val name = file.fileName.toString().removeSuffix(".kt")
            assertEquals(name, declaration.find(file.readText())?.groupValues?.get(1), "$file must declare a public fun interface")
            val compiled = classes.getValue("application").single { it.name == "$namespace.application.port.input.$name" }
            assertTrue(compiled.access and Opcodes.ACC_INTERFACE != 0, "$name must compile to an interface")
            assertEquals(1, compiled.abstractMethods, "$name must expose one operation")
        }
    }

    @Test public fun `Maven production dependencies preserve the inward module graph`() {
        for ((module, expected) in modules) {
            val dependencies = dependencies(root.resolve("$module/pom.xml"))
            val internal = dependencies.filter { it.group == namespace }.map { it.artifact }.toSet()
            assertEquals(expected, internal, "Unexpected production module dependencies in $module")
            if (module in setOf("domain", "application")) {
                assertTrue(dependencies.all { it.group == namespace || it.group == "org.jetbrains.kotlin" },
                    "Inner module $module must not introduce framework dependencies: $dependencies")
            }
        }
        val inherited = dependencies(root.resolve("pom.xml"))
        assertTrue(inherited.all { it.group == "org.jetbrains.kotlin" },
            "Parent production dependencies reach every module and must contain only Kotlin: $inherited")
    }

    @Test public fun `dependency scanner detects annotations generics and method body references`() {
        val writer = ClassWriter(0)
        writer.visit(Opcodes.V21, Opcodes.ACC_PUBLIC, "example/Probe", null, "java/lang/Object", null)
        writer.visitAnnotation("Lorg/springframework/stereotype/Service;", true).visitEnd()
        writer.visitField(Opcodes.ACC_PRIVATE, "values", "Ljava/util/List;",
            "Ljava/util/List<Lorg/bson/Document;>;", null).visitEnd()
        val method = writer.visitMethod(Opcodes.ACC_PUBLIC, "execute", "()V", null, null)
        method.visitCode()
        method.visitInsn(Opcodes.ACONST_NULL)
        method.visitMethodInsn(Opcodes.INVOKESTATIC, "example/OnlyInBody", "run", "(Lexample/Argument;)V", false)
        method.visitInsn(Opcodes.RETURN)
        method.visitMaxs(1, 1)
        method.visitEnd()
        writer.visitEnd()
        val found = inspect(writer.toByteArray()).dependencies
        assertTrue(found.containsAll(setOf("org.springframework.stereotype.Service", "org.bson.Document",
            "example.OnlyInBody", "example.Argument")), "Missing static references: $found")
    }

    private fun assertDependencies(inspected: List<CompiledClass>, rule: String, allowed: (String) -> Boolean) {
        assertFalse(inspected.isEmpty(), "Rule inspected no classes: $rule")
        val violations = inspected.flatMap { type ->
            type.dependencies.filterNot(allowed).sorted().map { "${type.name} -> $it" }
        }
        assertTrue(violations.isEmpty(), "$rule\n${violations.joinToString("\n")}")
    }

    private fun dependencies(pom: Path): List<Dependency> {
        val factory = DocumentBuilderFactory.newInstance()
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        val project = Files.newInputStream(pom).use { factory.newDocumentBuilder().parse(it).documentElement }
        val declarations = listOf(project) + project.children("profiles").flatMap { it.children("profile") }
        return declarations.flatMap { it.children("dependencies") }.flatMap { it.children("dependency") }
            .filter { it.text("scope") !in setOf("test", "import") }
            .map { Dependency(it.text("groupId"), it.text("artifactId")) }
    }

    private fun Element.children(name: String): List<Element> = (0 until childNodes.length)
        .map { childNodes.item(it) }.filterIsInstance<Element>().filter { it.tagName == name }

    private fun Element.text(name: String): String = children(name).singleOrNull()?.textContent?.trim().orEmpty()

    private fun String.inPackage(packageName: String): Boolean = this == packageName || startsWith("$packageName.")

    private fun inspect(bytes: ByteArray): CompiledClass {
        val reader = ClassReader(bytes)
        val references = linkedSetOf<String>()
        var abstractMethods = 0
        fun typeName(name: String?) {
            if (name != null) references += name.replace('/', '.')
        }
        fun descriptor(value: String?) {
            if (value != null) Regex("L([A-Za-z_$][A-Za-z_0-9$/]*)(?=[;<.])").findAll(value)
                .forEach { typeName(it.groupValues[1]) }
        }
        fun annotation(): AnnotationVisitor = object : AnnotationVisitor(Opcodes.ASM9) {
            override fun visit(name: String?, value: Any?) {
                if (value is Type) descriptor(value.descriptor)
            }
            override fun visitEnum(name: String?, descriptor: String, value: String) { descriptor(descriptor) }
            override fun visitAnnotation(name: String?, descriptor: String): AnnotationVisitor {
                descriptor(descriptor)
                return annotation()
            }
            override fun visitArray(name: String?): AnnotationVisitor = annotation()
        }
        val buffer = CharArray(reader.maxStringLength)
        for (index in 1 until reader.itemCount) {
            val item = reader.getItem(index)
            if (item == 0) continue
            when (reader.readByte(item - 1)) {
                7 -> reader.readUTF8(item, buffer)?.let { if (it.startsWith("[")) descriptor(it) else typeName(it) }
                12 -> descriptor(reader.readUTF8(item + 2, buffer))
                16 -> descriptor(reader.readUTF8(item, buffer))
            }
        }
        reader.accept(object : ClassVisitor(Opcodes.ASM9) {
            override fun visit(version: Int, access: Int, name: String, signature: String?, superName: String?, interfaces: Array<out String>?) {
                descriptor(signature)
                typeName(superName)
                interfaces?.forEach { typeName(it) }
            }
            override fun visitAnnotation(descriptor: String, visible: Boolean): AnnotationVisitor {
                descriptor(descriptor)
                return annotation()
            }
            override fun visitTypeAnnotation(typeRef: Int, typePath: TypePath?, descriptor: String, visible: Boolean): AnnotationVisitor {
                descriptor(descriptor)
                return annotation()
            }
            override fun visitField(access: Int, name: String, descriptor: String, signature: String?, value: Any?): FieldVisitor {
                descriptor(descriptor)
                descriptor(signature)
                return object : FieldVisitor(Opcodes.ASM9) {
                    override fun visitAnnotation(descriptor: String, visible: Boolean): AnnotationVisitor {
                        descriptor(descriptor)
                        return annotation()
                    }
                    override fun visitTypeAnnotation(typeRef: Int, typePath: TypePath?, descriptor: String, visible: Boolean): AnnotationVisitor {
                        descriptor(descriptor)
                        return annotation()
                    }
                }
            }
            override fun visitMethod(access: Int, name: String, descriptor: String, signature: String?, exceptions: Array<out String>?): MethodVisitor {
                descriptor(descriptor)
                descriptor(signature)
                exceptions?.forEach { typeName(it) }
                if (access and Opcodes.ACC_ABSTRACT != 0) abstractMethods++
                return object : MethodVisitor(Opcodes.ASM9) {
                    override fun visitAnnotation(descriptor: String, visible: Boolean): AnnotationVisitor {
                        descriptor(descriptor)
                        return annotation()
                    }
                    override fun visitParameterAnnotation(parameter: Int, descriptor: String, visible: Boolean): AnnotationVisitor {
                        descriptor(descriptor)
                        return annotation()
                    }
                    override fun visitTypeAnnotation(typeRef: Int, typePath: TypePath?, descriptor: String, visible: Boolean): AnnotationVisitor {
                        descriptor(descriptor)
                        return annotation()
                    }
                    override fun visitAnnotationDefault(): AnnotationVisitor = annotation()
                }
            }
        }, ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES)
        return CompiledClass(reader.className.replace('/', '.'), reader.access, abstractMethods, references)
    }

    private data class CompiledClass(val name: String, val access: Int, val abstractMethods: Int, val dependencies: Set<String>)
    private data class Dependency(val group: String, val artifact: String)
}
