package site.rafashafie.voxassist;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ArquiteturaTest {

    @Test
    @DisplayName("O domínio só depende de Java puro e dele mesmo")
    void dominioNaoDependeDeNadaDeFora() {
        var classes = new ClassFileImporter()
                .withImportOption(new ImportOption.DoNotIncludeTests())
                .importPackages("site.rafashafie.voxassist");

        noClasses().that().resideInAPackage("..dominio..")
                .should().dependOnClassesThat().resideOutsideOfPackages("java..", "..dominio..")
                .check(classes);
    }
}
