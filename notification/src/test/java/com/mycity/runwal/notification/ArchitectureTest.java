package com.mycity.runwal.notification;

import com.mycity.runwal.architecture.BoundedContextRules;
import com.mycity.runwal.architecture.BuildingBlockRules;
import com.mycity.runwal.architecture.CodingRules;
import com.mycity.runwal.architecture.DomainPurityRules;
import com.mycity.runwal.architecture.LayerRules;
import com.mycity.runwal.architecture.NamingRules;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.junit.ArchTests;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Every rule that can apply to this context, all strict. Notification is a generic context with no database and no
 * aggregate (its only REST endpoint is Meta's webhook), so the rules about those building blocks have nothing to
 * check here and are left out (BB-01/04/05/09, Spring Data repositories, NAME-02/04). Add a rule back the moment
 * this module gets the building block it is about.
 */
@AnalyzeClasses(packages = "com.mycity.runwal.notification", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule layeredArchitecture = LayerRules.LAYERED_ARCHITECTURE;
    @ArchTest
    static final ArchRule interfacesMustNotDependOnDomainOrInfrastructure =
            LayerRules.INTERFACES_MUST_NOT_DEPEND_ON_DOMAIN_OR_INFRASTRUCTURE;
    @ArchTest
    static final ArchRule domainMustNotDependOnOuterLayers = LayerRules.DOMAIN_MUST_NOT_DEPEND_ON_OUTER_LAYERS;
    @ArchTest
    static final ArchRule applicationMustNotDependOnOuterLayers =
            LayerRules.APPLICATION_MUST_NOT_DEPEND_ON_INFRASTRUCTURE_OR_INTERFACES;
    @ArchTest
    static final ArchRule noCyclesBetweenLayers = LayerRules.NO_CYCLES_BETWEEN_LAYERS;
    @ArchTest
    static final ArchRule noCyclesBetweenAggregates = LayerRules.NO_CYCLES_BETWEEN_AGGREGATES;

    @ArchTest
    static final ArchTests domainPurityRules = ArchTests.in(DomainPurityRules.class);

    @ArchTest
    static final ArchRule valueObjectsAreImmutable = BuildingBlockRules.VALUE_OBJECTS_ARE_IMMUTABLE;
    @ArchTest
    static final ArchRule innerEntitiesAreNotPublic = BuildingBlockRules.INNER_ENTITIES_ARE_NOT_PUBLIC;
    @ArchTest
    static final ArchRule domainServicesAreStateless = BuildingBlockRules.DOMAIN_SERVICES_ARE_STATELESS_AND_IN_DOMAIN_SERVICE;
    @ArchTest
    static final ArchRule applicationServicesLiveInApplicationService =
            BuildingBlockRules.APPLICATION_SERVICES_LIVE_IN_APPLICATION_SERVICE;
    @ArchTest
    static final ArchRule transactionsOnlyInApplicationServices =
            BuildingBlockRules.TRANSACTIONS_ONLY_IN_APPLICATION_SERVICES;

    @ArchTest
    static final ArchRule restControllersAreNamedController = NamingRules.REST_CONTROLLERS_ARE_NAMED_CONTROLLER;
    @ArchTest
    static final ArchRule clientsAreNamedClientOrAdapter = NamingRules.CLIENTS_ARE_NAMED_CLIENT_OR_ADAPTER;

    @ArchTest
    static final ArchTests boundedContextRules = ArchTests.in(BoundedContextRules.class);
    @ArchTest
    static final ArchTests codingRules = ArchTests.in(CodingRules.class);
}
