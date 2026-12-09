package chromium.framework;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * The framework is what features see of the game, so it holds no game, platform or TeaVM types:
 * only the JDK's basics, JSpecify, and Gson's tree API for the config.
 */
@AnalyzeClasses(packages = "chromium.framework", importOptions = ImportOption.DoNotIncludeTests.class)
class BoundaryTest {

    @ArchTest
    static final ArchRule onlyJdkAndJspecify = classes()
            .that()
            .resideOutsideOfPackage("chromium.framework.config..")
            .should()
            .onlyDependOnClassesThat()
            .resideInAnyPackage("java.lang..", "java.util..", "java.io", "org.jspecify..", "chromium.framework..");

    @ArchTest
    static final ArchRule configAddsGson = classes()
            .that()
            .resideInAPackage("chromium.framework.config..")
            .should()
            .onlyDependOnClassesThat()
            .resideInAnyPackage(
                    "java.lang..",
                    "java.util..",
                    "java.io",
                    "org.jspecify..",
                    "com.google.gson..",
                    "chromium.framework..");
}
