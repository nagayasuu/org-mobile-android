package com.nagayasuu.orgmobile.architecture

import com.nagayasuu.orgmobile.MainActivity
import com.tngtech.archunit.core.domain.JavaClass
import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.library.dependencies.SliceAssignment
import com.tngtech.archunit.library.dependencies.SliceIdentifier
import com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices
import org.junit.Assert.assertTrue
import org.junit.Test

class PackageDependencyTest {
    @Test
    fun productionPackages_areFreeOfCycles() {
        val activity = MainActivity::class.java
        val appClasses = checkNotNull(
            activity.protectionDomain?.codeSource?.location
        )
        val classes = ClassFileImporter().importUrl(appClasses)

        val rule = slices().assignedFrom(ProductionPackages)
            .should().beFreeOfCycles()

        assertTrue(classes.contain(activity))
        rule.check(classes)
    }

    private object ProductionPackages : SliceAssignment {
        override fun getDescription() = "production packages"

        override fun getIdentifierOf(javaClass: JavaClass): SliceIdentifier =
            SliceIdentifier.of(javaClass.packageName)
    }
}
