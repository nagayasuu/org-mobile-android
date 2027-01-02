package com.nagayasuu.orgmobile.architecture

import com.nagayasuu.orgmobile.MainActivity
import com.nagayasuu.orgmobile.data.note.InMemoryNoteRepository
import com.nagayasuu.orgmobile.ui.note.NoteViewModel
import com.tngtech.archunit.core.domain.JavaClass
import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods
import com.tngtech.archunit.library.dependencies.SliceAssignment
import com.tngtech.archunit.library.dependencies.SliceIdentifier
import com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PackageDependencyTest {
    private val classes by lazy {
        val activity = MainActivity::class.java
        val appClasses = checkNotNull(
            activity.protectionDomain?.codeSource?.location
        )
        ClassFileImporter().importUrl(appClasses)
    }

    @Test
    fun repositoriesAndScreensRespectBoundaries() {
        assertTrue(classes.contain(InMemoryNoteRepository::class.java))
        assertTrue(classes.contain(NoteViewModel::class.java))
        assertFalse(classes.contain(javaClass))
        noClasses().that().resideInAPackage("..data..")
            .should().dependOnClassesThat().resideInAPackage("..ui..")
            .check(classes)
        noClasses().that().resideInAPackage("..ui..")
            .should().dependOnClassesThat()
            .haveFullyQualifiedName(InMemoryNoteRepository::class.java.name)
            .check(classes)
        noMethods().that().arePublic().and().areDeclaredInClassesThat()
            .haveSimpleNameEndingWith("ViewModel")
            .and().haveNameStartingWith("get")
            .should().haveRawReturnType(MutableStateFlow::class.java)
            .check(classes)
    }

    @Test
    fun productionPackages_areFreeOfCycles() {

        val rule = slices().assignedFrom(ProductionPackages)
            .should().beFreeOfCycles()

        assertTrue(classes.contain(MainActivity::class.java))
        rule.check(classes)
    }

    private object ProductionPackages : SliceAssignment {
        override fun getDescription() = "production packages"

        override fun getIdentifierOf(javaClass: JavaClass): SliceIdentifier {
            // Generated resource IDs share the namespace with the activity.
            val resources = MainActivity::class.java.packageName + ".R"
            val name = javaClass.name
            return if (name == resources || name.startsWith("$resources\$")) {
                SliceIdentifier.of(resources)
            } else {
                SliceIdentifier.of(javaClass.packageName)
            }
        }
    }
}
