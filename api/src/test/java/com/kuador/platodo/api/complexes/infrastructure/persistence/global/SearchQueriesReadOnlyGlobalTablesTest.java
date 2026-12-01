package com.kuador.platodo.api.complexes.infrastructure.persistence.global;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.lang.classfile.ClassFile;
import java.lang.classfile.constantpool.StringEntry;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.StreamSupport;

import org.junit.jupiter.api.Test;

/**
 * Exception of ADR-008 («excepción de consulta», required by PLATODO-141): the search reads the complexes of every
 * tenant in one statement, so every statement of {@link SqlComplexSearchCatalog} may reference only the public tables
 * of the global schema, always through the schema of the global persistence unit ({@code {h-schema}}), and never a
 * tenant schema nor the search_path. It inspects the SQL as compiled into the class, so a new statement is covered.
 */
class SearchQueriesReadOnlyGlobalTablesTest {

    private static final Set<String> GLOBAL_SEARCH_TABLES = Set.of("complex_catalog", "location_zone", "location_city");
    private static final String GLOBAL_SCHEMA = "{h-schema}";
    private static final Pattern STATEMENT = Pattern.compile("(?is)^\\s*select\\b.*\\bfrom\\b.*");
    /** What follows FROM or JOIN: a subquery, or a table with its optional schema. */
    private static final Pattern TABLE_REFERENCE =
            Pattern.compile("(?i)\\b(?:from|join)\\s+(\\(|(\\{h-schema})?\"?([a-z_][a-z0-9_$.\"]*))");
    private static final Pattern SCHEMA_SWITCH = Pattern.compile("(?i)search_path|set\\s+schema|\\bt_[0-9a-f]{32}\\b");

    @Test
    void everyStatementReadsOnlyTheGlobalSearchTables() throws IOException {
        List<String> statements = statementsOf(SqlComplexSearchCatalog.class);

        assertThat(statements).as("statements of the search").hasSizeGreaterThanOrEqualTo(6);
        for (String sql : statements) {
            assertThat(SCHEMA_SWITCH.matcher(sql).find()).as("schema switch in %s", sql).isFalse();
            Matcher reference = TABLE_REFERENCE.matcher(sql);
            int tables = 0;
            while (reference.find()) {
                if (reference.group(1).equals("(")) {
                    continue;
                }
                tables++;
                assertThat(reference.group(2)).as("schema of a table in %s", sql).isEqualTo(GLOBAL_SCHEMA);
                assertThat(GLOBAL_SEARCH_TABLES).as("table in %s", sql).contains(reference.group(3));
            }
            assertThat(tables).as("tables of %s", sql).isPositive();
        }
    }

    @Test
    void theCheckRejectsATenantTableAndAnotherSchema() {
        assertThat(violates("SELECT 1 FROM {h-schema}complex_catalog c JOIN booking b ON true")).isTrue();
        assertThat(violates("SELECT 1 FROM t_0a0a0a0a000040008000000000000000a.court c")).isTrue();
        assertThat(violates("SELECT 1 FROM {h-schema}tenant t")).isTrue();
        assertThat(violates("SELECT count(*) FROM (SELECT 1 FROM {h-schema}complex_catalog c) nearby")).isFalse();
    }

    private static boolean violates(String sql) {
        Matcher reference = TABLE_REFERENCE.matcher(sql);
        while (reference.find()) {
            if (!reference.group(1).equals("(") && (!GLOBAL_SCHEMA.equals(reference.group(2))
                    || !GLOBAL_SEARCH_TABLES.contains(reference.group(3)))) {
                return true;
            }
        }
        return SCHEMA_SWITCH.matcher(sql).find();
    }

    private static List<String> statementsOf(Class<?> type) throws IOException {
        try (InputStream in = type.getResourceAsStream(type.getSimpleName() + ".class")) {
            return StreamSupport.stream(ClassFile.of().parse(in.readAllBytes()).constantPool().spliterator(), false)
                    .filter(StringEntry.class::isInstance)
                    .map(entry -> ((StringEntry) entry).stringValue())
                    .filter(text -> STATEMENT.matcher(text).matches())
                    .toList();
        }
    }
}
