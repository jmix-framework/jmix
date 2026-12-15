/*
 * Copyright 2026 Haulmont.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package jpql_user_permissions;

import io.jmix.core.DataManager;
import io.jmix.core.Metadata;
import io.jmix.core.security.AccessDeniedException;
import io.jmix.reports.ReportsTestConfiguration;
import io.jmix.reports.entity.DataSet;
import io.jmix.reports.entity.DataSetType;
import io.jmix.reports.libintegration.JpqlDataLoader;
import io.jmix.reports.test_support.AuthenticatedAsSystem;
import io.jmix.reports.test_support.entity.GameTitle;
import io.jmix.reports.test_support.entity.Publisher;
import io.jmix.reports.yarg.exception.DataLoadingException;
import io.jmix.reports.yarg.loaders.ReportDataLoader;
import io.jmix.reports.yarg.loaders.factory.ReportLoaderFactory;
import io.jmix.security.model.RowLevelPolicy;
import llm_data_set.test_support.DenyingLoadValuesConstraint;
import llm_data_set.test_support.LlmQueryExecutionTestConfiguration;
import llm_data_set.test_support.TestRowLevelPolicies;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * A JPQL data set that applies the permissions of the user running the report: it is executed through
 * {@code DataManager}, with what that brings, and refuses what {@code DataManager} cannot apply them to.
 */
@ExtendWith({SpringExtension.class, AuthenticatedAsSystem.class})
@ContextConfiguration(classes = {ReportsTestConfiguration.class, LlmQueryExecutionTestConfiguration.class})
class JpqlUserPermissionsExecutionTest {

    /**
     * Prefixes the names of this test's own rows: the module's tests share one database, so every query here
     * selects its own rows and the cleanup deletes only those.
     */
    static final String OWN = "JpqlUserPermissions ";

    @Autowired
    ReportLoaderFactory loaderFactory;

    @Autowired
    DenyingLoadValuesConstraint denyingConstraint;

    @Autowired
    TestRowLevelPolicies rowLevelPolicies;

    @Autowired
    DataManager dataManager;

    @Autowired
    Metadata metadata;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @AfterEach
    void cleanup() {
        denyingConstraint.reset();
        rowLevelPolicies.reset();
        jdbcTemplate.update("delete from GAME_TITLE where NAME like ?", OWN + "%");
        jdbcTemplate.update("delete from PUBLISHER where NAME like ?", OWN + "%");
    }

    @Test
    void loadData_appliesRowLevelPolicyOfTheEntityItSelectsFrom() {
        publisher("Nintendo");
        publisher("Ubisoft");
        hidePublishersOtherThan("Nintendo");
        DataSet dataSet = jpqlDataSet(
                "select p.name as \"name\" from Publisher p where p.name like ${name} order by p.name");

        List<Map<String, Object>> rows = loader().loadData(dataSet, null, Map.of("name", OWN + "%"));

        assertThat(rows).containsExactly(Map.of("name", OWN + "Nintendo"));
    }

    @Test
    void loadData_dataSetFromBeforeTheOption_runsAsBefore() {
        publisher("Nintendo");
        publisher("Ubisoft");
        hidePublishersOtherThan("Nintendo");
        DataSet dataSet = jpqlDataSet(
                "select p.name as \"name\" from Publisher p where p.name like ${name} order by p.name");
        dataSet.setUseDataManager(null);

        List<Map<String, Object>> rows = loader().loadData(dataSet, null, Map.of("name", OWN + "%"));

        assertThat(rows).containsExactly(Map.of("name", OWN + "Nintendo"), Map.of("name", OWN + "Ubisoft"));
    }

    @Test
    void loadData_keysRowsByTheAliasesOfEveryColumnAndMasksDeniedOnes() {
        // The shape the report wizard writes — quoted dotted aliases and a left join per nested attribute — plus
        // a conditional column and a call with a comma inside: the columns are handed to the query by position,
        // so each of them has to be counted as one.
        Publisher nintendo = publisher("Nintendo");
        game("Tetris", new BigDecimal("5"), nintendo);
        game("Zelda", new BigDecimal("9"), nintendo);
        denyingConstraint.denySelectedPath("releaseDate");
        DataSet dataSet = jpqlDataSet("""
                select e.name as "name",
                e.releaseDate as "released",
                case when e.price > 6 then 'expensive' else 'cheap' end as "category",
                publisher.name as "publisher.name",
                concat(e.name, '!') as "shout"
                from GameTitle e
                left join e.publisher publisher
                where e.name like ${name}
                order by e.name""");

        List<Map<String, Object>> rows = loader().loadData(dataSet, null, Map.of("name", OWN + "%"));

        Map<String, Object> tetris = new HashMap<>();
        tetris.put("name", OWN + "Tetris");
        tetris.put("released", null);
        tetris.put("category", "cheap");
        tetris.put("shout", OWN + "Tetris!");
        tetris.put("publisher.name", OWN + "Nintendo");
        Map<String, Object> zelda = new HashMap<>(tetris);
        zelda.put("name", OWN + "Zelda");
        zelda.put("category", "expensive");
        zelda.put("shout", OWN + "Zelda!");
        assertThat(rows).containsExactly(tetris, zelda);
    }

    @Test
    void loadData_bindsParametersAndDropsTheConditionsOfEmptyOnes() {
        publisher("Nintendo");
        publisher("Ubisoft");
        publisher("Activision");
        DataSet dataSet = jpqlDataSet("select p.name as \"name\" from Publisher p "
                + "where p.name in ${names} and p.name like ${prefix} order by p.name");
        Map<String, Object> params = new HashMap<>();
        params.put("names", List.of(OWN + "Ubisoft", OWN + "Nintendo"));
        params.put("prefix", null);

        List<Map<String, Object>> rows = loader().loadData(dataSet, null, params);

        assertThat(rows).containsExactly(Map.of("name", OWN + "Nintendo"), Map.of("name", OWN + "Ubisoft"));
    }

    @Test
    void loadData_entityTheUserMayNotRead_isRefusedNamingIt() {
        game("Tetris", new BigDecimal("5"), publisher("Nintendo"));
        denyingConstraint.denyEntity("Publisher");
        DataSet dataSet = jpqlDataSet("select g.name as \"game\", p.name as \"publisher\" "
                + "from GameTitle g join g.publisher p where g.name like ${name}");

        assertThatThrownBy(() -> loader().loadData(dataSet, null, Map.of("name", OWN + "%")))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Publisher")
                .hasMessageNotContaining("GameTitle");
    }

    @Test
    void loadData_entitySelectedWhole_isRefused() {
        // Attribute permissions are applied by masking selected columns, and an entity handed back whole would
        // carry the very attributes masking hides.
        publisher("Nintendo");
        DataSet byAlias = jpqlDataSet("select p from Publisher p where p.name like ${name}");
        DataSet byObject = jpqlDataSet(
                "select object(p) as \"publisher\" from Publisher p where p.name like ${name}");
        // The parser hands the column back as "g.publisherp", the alias glued to the path.
        DataSet byPathAliasedWithoutAs = jpqlDataSet("select g.publisher p from GameTitle g where g.name like ${name}");
        DataSet byPathInParentheses = jpqlDataSet(
                "select (g.publisher) as \"publisher\" from GameTitle g where g.name like ${name}");

        assertThatThrownBy(() -> loader().loadData(byAlias, null, Map.of("name", OWN + "%")))
                .isInstanceOf(DataLoadingException.class)
                .hasMessageContainingAll("Data", "Publisher", "attributes");
        assertThatThrownBy(() -> loader().loadData(byObject, null, Map.of("name", OWN + "%")))
                .isInstanceOf(DataLoadingException.class)
                .hasMessageContainingAll("Data", "object(p)", "attributes");
        assertThatThrownBy(() -> loader().loadData(byPathAliasedWithoutAs, null, Map.of("name", OWN + "%")))
                .isInstanceOf(DataLoadingException.class)
                .hasMessageContainingAll("Data", "g.publisher", "attributes");
        assertThatThrownBy(() -> loader().loadData(byPathInParentheses, null, Map.of("name", OWN + "%")))
                .isInstanceOf(DataLoadingException.class)
                .hasMessageContainingAll("Data", "g.publisher", "attributes");
    }

    @Test
    void loadData_entityPathInsideAColumnOrASubquery_runs() {
        // Only a column that is the entity itself hands the entity back. A path to an entity inside an aggregate
        // or in the select clause of a subquery yields values, and these are ordinary report queries.
        Publisher nintendo = publisher("Nintendo");
        game("Tetris", new BigDecimal("5"), nintendo);
        game("Zelda", new BigDecimal("9"), nintendo);
        game("Rayman", new BigDecimal("7"), publisher("Ubisoft"));
        DataSet dataSet = jpqlDataSet("""
                select count(distinct g.publisher) as "publishers"
                from GameTitle g
                where g.publisher in (select h.publisher from GameTitle h where h.name like ${name})""");

        List<Map<String, Object>> rows = loader().loadData(dataSet, null, Map.of("name", OWN + "%"));

        assertThat(rows).containsExactly(Map.of("publishers", 2L));
    }

    @Test
    void loadData_columnWithoutAlias_isRefused() {
        // Columns are handed to the query by position, so a column without an alias would shift every value
        // after it under the wrong name.
        publisher("Nintendo");
        DataSet dataSet = jpqlDataSet("select p.name, p.id as \"id\" from Publisher p where p.name like ${name}");

        assertThatThrownBy(() -> loader().loadData(dataSet, null, Map.of("name", OWN + "%")))
                .isInstanceOf(DataLoadingException.class)
                .hasMessageContaining("aliases");
    }

    @Test
    void loadDataStreaming_isRefused() {
        // Streaming reads a database cursor through EntityManager, past every permission of the user.
        publisher("Nintendo");
        DataSet dataSet = jpqlDataSet("select p.name as \"name\" from Publisher p where p.name like ${name}");
        JpqlDataLoader loader = (JpqlDataLoader) loader();

        assertThatThrownBy(() -> loader.loadDataStreaming(dataSet, null, Map.of("name", OWN + "%"),
                (Iterator<Map<String, Object>> rows) -> rows.hasNext()))
                .isInstanceOf(DataLoadingException.class)
                .hasMessageContaining("stream");
    }

    void hidePublishersOtherThan(String name) {
        rowLevelPolicies.add("Publisher", new RowLevelPolicy("Publisher", "{E}.name = '" + OWN + name + "'", null));
    }

    Publisher publisher(String name) {
        Publisher publisher = metadata.create(Publisher.class);
        publisher.setName(OWN + name);
        return dataManager.unconstrained().save(publisher);
    }

    GameTitle game(String name, BigDecimal price, Publisher publisher) {
        GameTitle game = metadata.create(GameTitle.class);
        game.setName(OWN + name);
        game.setPrice(price);
        game.setReleaseDate(LocalDate.of(2026, 1, 1));
        game.setPublisher(publisher);
        return dataManager.unconstrained().save(game);
    }

    DataSet jpqlDataSet(String query) {
        DataSet dataSet = metadata.create(DataSet.class);
        dataSet.setName("Data");
        dataSet.setType(DataSetType.JPQL);
        dataSet.setText(query);
        dataSet.setUseDataManager(true);
        return dataSet;
    }

    ReportDataLoader loader() {
        return loaderFactory.createDataLoader(DataSetType.JPQL.getCode());
    }
}
