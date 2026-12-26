package com.iscms.backend.common.config;

import org.hibernate.boot.model.FunctionContributions;
import org.hibernate.boot.model.FunctionContributor;
import org.hibernate.type.StandardBasicTypes;

/**
 * Registers MySQL 8.0 FULLTEXT MATCH(...) AGAINST(... IN BOOLEAN MODE) SQL functions
 * for Hibernate 6 Criteria API / JPA Specifications.
 */
public class MysqlFullTextFunctionContributor implements FunctionContributor {

    @Override
    public void contributeFunctions(FunctionContributions functionContributions) {
        var registry = functionContributions.getFunctionRegistry();
        var doubleType = functionContributions.getTypeConfiguration()
                .getBasicTypeRegistry()
                .resolve(StandardBasicTypes.DOUBLE);

        registry.registerPattern(
                "ft_match_1",
                "match(?1) against (?2 in boolean mode)",
                doubleType
        );
        registry.registerPattern(
                "ft_match_2",
                "match(?1, ?2) against (?3 in boolean mode)",
                doubleType
        );
        registry.registerPattern(
                "ft_match_3",
                "match(?1, ?2, ?3) against (?4 in boolean mode)",
                doubleType
        );
        registry.registerPattern(
                "ft_match_4",
                "match(?1, ?2, ?3, ?4) against (?5 in boolean mode)",
                doubleType
        );
    }
}
