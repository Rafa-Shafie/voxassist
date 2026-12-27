package site.rafashafie.voxassist;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ArquiteturaTest {

    private static final JavaClasses CLASSES = new ClassFileImporter()
            .withImportOption(new ImportOption.DoNotIncludeTests())
            .importPackages("site.rafashafie.voxassist");

    @Test
    @DisplayName("O domínio só depende de Java puro e dele mesmo")
    void dominioNaoDependeDeNadaDeFora() {
        noClasses().that().resideInAPackage("..dominio..")
                .should().dependOnClassesThat().resideOutsideOfPackages("java..", "..dominio..")
                .check(CLASSES);
    }

    @Test
    @DisplayName("Os casos de uso não conhecem banco nem web")
    void aplicacaoNaoDependeDosAdaptadores() {
        noClasses().that().resideInAPackage("..aplicacao..")
                .should().dependOnClassesThat().resideInAPackage("..adaptador..")
                .check(CLASSES);
    }

    @Test
    @DisplayName("Só o adaptador da IA conhece o Spring AI")
    void soOAdaptadorDaIaConheceOSpringAi() {
        noClasses().that().resideOutsideOfPackage("..adaptador.ia..")
                .should().dependOnClassesThat().resideInAnyPackage("org.springframework.ai..", "com.google.genai..")
                .check(CLASSES);
    }

    @Test
    @DisplayName("A web, o banco e a IA não se conhecem")
    void adaptadoresNaoSeConhecem() {
        noClasses().that().resideInAPackage("..adaptador.web..")
                .should().dependOnClassesThat().resideInAnyPackage("..adaptador.banco..", "..adaptador.ia..")
                .check(CLASSES);
        noClasses().that().resideInAPackage("..adaptador.banco..")
                .should().dependOnClassesThat().resideInAnyPackage("..adaptador.web..", "..adaptador.ia..")
                .check(CLASSES);
        noClasses().that().resideInAPackage("..adaptador.ia..")
                .should().dependOnClassesThat().resideInAnyPackage("..adaptador.web..", "..adaptador.banco..")
                .check(CLASSES);
    }
}
