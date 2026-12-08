package com.mandi.architecture;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noMethods;

import java.time.LocalDate;

import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.RestController;

import jakarta.persistence.Entity;

import com.mandi.application.port.out.FirmRepositoryPort;
import com.mandi.application.port.out.JournalRepositoryPort;
import com.mandi.application.port.out.StockRepositoryPort;
import com.mandi.domain.entity.base.BaseEntity;
import com.mandi.domain.entity.firm.DocumentSequence;
import com.mandi.domain.entity.ledger.JournalEntry;
import com.mandi.domain.entity.stock.StockBalance;
import com.mandi.domain.entity.stock.StockMovement;
import com.mandi.domain.enums.DocumentType;
import com.mandi.domain.policy.RuleDates;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;

/**
 * The structure in docs/architecture.md, executable (section 8). A rule that is not in
 * this file is a suggestion. Rules on packages that have no classes yet are allowed to
 * be empty and start biting the day the first class arrives.
 */
@AnalyzeClasses(packages = "com.mandi", importOptions = ImportOption.DoNotIncludeTests.class)
class LayerRulesTest {

    private static final String API = "com.mandi.api..";
    private static final String APPLICATION = "com.mandi.application..";
    private static final String DOMAIN = "com.mandi.domain..";
    private static final String INFRASTRUCTURE = "com.mandi.infrastructure..";
    private static final String CONFIG_PROPERTIES = "com.mandi.infrastructure.config.properties..";
    private static final String COMMON = "com.mandi.common..";

    // 1. domain imports the JDK, JPA mapping annotations, Lombok and itself - no Spring
    //    (reference ARCHITECTURE.md 3.1: annotations are metadata, Spring is behaviour)
    @ArchTest
    static final ArchRule domain_has_no_spring = classes()
            .that().resideInAPackage(DOMAIN)
            .should().onlyDependOnClassesThat().resideInAnyPackage(
                    "java..", "jakarta.persistence..", "org.hibernate.annotations..", "org.hibernate.type..",
                    "lombok..", DOMAIN)
            .allowEmptyShould(true);

    // 2. api reaches application only through port.in, domain only through enums
    @ArchTest
    static final ArchRule api_uses_only_inbound_ports = noClasses()
            .that().resideInAPackage(API)
            .should().dependOnClassesThat().resideInAnyPackage(
                    "com.mandi.application.service..", "com.mandi.application.mapper..",
                    "com.mandi.application.support..", "com.mandi.application.port.out..",
                    "com.mandi.domain.entity..", "com.mandi.domain.policy..", "com.mandi.domain.exception..",
                    "org.springframework.data..", "jakarta.persistence..");

    // 2b / 3b. the one inward arrow: config.properties, and nothing else from infrastructure
    @ArchTest
    static final ArchRule api_and_application_use_only_config_properties_from_infrastructure = noClasses()
            .that().resideInAnyPackage(API, APPLICATION)
            .should().dependOnClassesThat(resideInAPackage(INFRASTRUCTURE).and(not(resideInAPackage(CONFIG_PROPERTIES))));

    // 3. application knows nothing of HTTP or SQL
    @ArchTest
    static final ArchRule application_knows_no_http_or_sql = noClasses()
            .that().resideInAPackage(APPLICATION)
            .should().dependOnClassesThat().resideInAnyPackage(
                    API, "org.springframework.data..", "jakarta.persistence.EntityManager",
                    "org.springframework.web..", "org.springframework.http..", "jakarta.servlet..");

    // 4. Spring Data repositories live in infrastructure only
    @ArchTest
    static final ArchRule spring_data_only_in_infrastructure = noClasses()
            .that().resideOutsideOfPackage(INFRASTRUCTURE)
            .should().dependOnClassesThat().resideInAPackage("org.springframework.data..");

    // 4b. @Entity classes: domain.entity, plus the idempotency key (a web concern, as in the reference)
    @ArchTest
    static final ArchRule entities_live_in_domain_entity = classes()
            .that().areAnnotatedWith(Entity.class)
            .should().resideInAnyPackage("com.mandi.domain.entity..", "com.mandi.infrastructure.idempotency..");

    // 4c. every entity has the standard id + audit base, except the tables without a plain id
    @ArchTest
    static final ArchRule entities_extend_base_entity = classes()
            .that().areAnnotatedWith(Entity.class)
            .and().doNotHaveSimpleName("PlatformAdmin")   // primary key = user_id
            .and().doNotHaveSimpleName("StockBalance")    // primary key = firm + godown + crop
            .should().beAssignableTo(BaseEntity.class);

    // 5. common is a leaf: it knows no layer
    @ArchTest
    static final ArchRule common_knows_no_layer = noClasses()
            .that().resideInAPackage(COMMON)
            .should().dependOnClassesThat().resideInAnyPackage(API, APPLICATION, DOMAIN, INFRASTRUCTURE);

    // 6. infrastructure calls application only through ports
    @ArchTest
    static final ArchRule infrastructure_uses_only_ports = noClasses()
            .that().resideInAPackage(INFRASTRUCTURE)
            .should().dependOnClassesThat().resideInAnyPackage(
                    API, "com.mandi.application.service..", "com.mandi.application.mapper..", "com.mandi.application.support..");

    // 7. @Transactional only in application.service
    @ArchTest
    static final ArchRule transactional_classes_only_in_services = noClasses()
            .that().resideOutsideOfPackage("com.mandi.application.service..")
            .should().beAnnotatedWith(Transactional.class);

    @ArchTest
    static final ArchRule transactional_methods_only_in_services = noMethods()
            .that().areDeclaredInClassesThat().resideOutsideOfPackage("com.mandi.application.service..")
            .should().beAnnotatedWith(Transactional.class);

    // 8. every inbound port has exactly one method
    @ArchTest
    static final ArchRule use_cases_have_one_method = classes()
            .that().resideInAPackage("com.mandi.application.port.in").and().areInterfaces()
            .should(haveExactlyOneMethod())
            .andShould().haveSimpleNameEndingWith("UseCase");

    // 9. commands, queries and results are records with telling names
    @ArchTest
    static final ArchRule port_dtos_are_records = classes()
            .that().resideInAPackage("com.mandi.application.port.in.dto..")
            .and().areTopLevelClasses()
            .should(beRecords());

    @ArchTest
    static final ArchRule port_dtos_are_named_for_their_role = classes()
            .that().resideInAPackage("com.mandi.application.port.in.dto..")
            .and().areTopLevelClasses()
            .should().haveSimpleNameEndingWith("Command")
            .orShould().haveSimpleNameEndingWith("Query")
            .orShould().haveSimpleNameEndingWith("Result");

    // 10. no domain entity leaves the application layer
    @ArchTest
    static final ArchRule use_cases_never_return_entities = noMethods()
            .that().areDeclaredInClassesThat().resideInAPackage("com.mandi.application.port.in..")
            .should().haveRawReturnType(resideInAPackage("com.mandi.domain.entity.."))
            .allowEmptyShould(true);

    // 11. controllers only under api.v1 (versioned) or api.webhook
    @ArchTest
    static final ArchRule controllers_live_in_api = classes()
            .that().areAnnotatedWith(RestController.class)
            .should().resideInAnyPackage("com.mandi.api.v1..", "com.mandi.api.webhook..");

    // 12. every @Configuration in infrastructure.config
    @ArchTest
    static final ArchRule configuration_lives_in_infrastructure_config = classes()
            .that().areAnnotatedWith(Configuration.class)
            .should().resideInAPackage("com.mandi.infrastructure.config..");

    // 13. names that carry no information are not allowed
    @ArchTest
    static final ArchRule no_utils_or_impl_classes = noClasses()
            .should().haveSimpleNameEndingWith("Utils")
            .orShould().haveSimpleNameEndingWith("Util")
            .orShould().haveSimpleNameEndingWith("ServiceImpl")
            .orShould().haveSimpleNameEndingWith("Helper");

    // Single doors (docs/architecture.md 3.4) get their rule here when each class is written:
    // JournalPoster, StockLedger, PeriodGuard, DocumentNumberAllocator, AuditRecorder.

    // 14. PeriodGuard alone decides whether a business date is locked (Data Model 9.1)
    @ArchTest
    static final ArchRule only_period_guard_reads_the_lock_rule = noClasses()
            .that().doNotHaveFullyQualifiedName("com.mandi.application.service.period.PeriodGuard")
            .should().callMethod(RuleDates.class, "locked", LocalDate.class, LocalDate.class);

    // 15. JournalPoster alone writes journal entries; StockLedger alone writes stock movements and balances
    @ArchTest
    static final ArchRule only_journal_poster_writes_the_journal = noClasses()
            .that().doNotHaveFullyQualifiedName("com.mandi.application.service.ledger.JournalPoster")
            .should().callMethod(JournalRepositoryPort.class, "saveEntry", JournalEntry.class);

    @ArchTest
    static final ArchRule only_stock_ledger_writes_stock = noClasses()
            .that().doNotHaveFullyQualifiedName("com.mandi.application.service.stock.StockLedger")
            .should().callMethod(StockRepositoryPort.class, "saveMovement", StockMovement.class)
            .orShould().callMethod(StockRepositoryPort.class, "saveBalance", StockBalance.class)
            .orShould().callMethod(StockRepositoryPort.class, "lockBalance", long.class, long.class, long.class);

    // 16. DocumentNumberAllocator alone takes document numbers (one series per firm, type and year)
    @ArchTest
    static final ArchRule only_the_allocator_takes_numbers = noClasses()
            .that().doNotHaveFullyQualifiedName("com.mandi.application.service.firm.DocumentNumberAllocator")
            .should().callMethod(FirmRepositoryPort.class, "lockDocumentSequence", long.class, DocumentType.class,
                    String.class, String.class)
            .orShould().callMethod(FirmRepositoryPort.class, "saveDocumentSequence", DocumentSequence.class);

    private static ArchCondition<JavaClass> haveExactlyOneMethod() {
        return new ArchCondition<>("have exactly one method") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                int count = item.getMethods().size();
                if (count != 1) {
                    events.add(SimpleConditionEvent.violated(item,
                            item.getName() + " has " + count + " methods; a use case has exactly one"));
                }
            }
        };
    }

    private static ArchCondition<JavaClass> beRecords() {
        return new ArchCondition<>("be records") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                if (!item.isRecord()) {
                    events.add(SimpleConditionEvent.violated(item, item.getName() + " is not a record"));
                }
            }
        };
    }
}
