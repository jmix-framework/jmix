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

package bean_validation;

import com.jayway.jsonpath.ReadContext;
import org.apache.http.HttpStatus;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import test_support.AbstractRestControllerFT;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static test_support.RestTestUtils.*;

/**
 * Validation of an entity whose class-level constraint reads attributes of a referenced entity.
 */
public class NestedEntityValidationFT extends AbstractRestControllerFT {

    private final UUID rootId = UUID.randomUUID();
    private final UUID validNestedId = UUID.randomUUID();
    private final UUID otherValidNestedId = UUID.randomUUID();
    private final UUID invalidNestedId = UUID.randomUUID();

    @Override
    public void prepareDb() {
        insertNested(validNestedId, "test");
        insertNested(otherValidNestedId, "test");
        insertNested(invalidNestedId, "other");
    }

    @AfterEach
    void cleanUp() {
        jdbcTemplate.update("delete from REST_ROOT_ENTITY");
        jdbcTemplate.update("delete from REST_NESTED_ENTITY");
    }

    @Test
    void createEntity_validReference_created() throws Exception {
        try (CloseableHttpResponse response = sendPost(url(), oauthToken, rootJson(validNestedId), null)) {
            assertEquals(HttpStatus.SC_CREATED, statusCode(response));
        }
        assertEquals(validNestedId, loadNestedId());
    }

    @Test
    void createEntity_invalidReference_validationFails() throws Exception {
        try (CloseableHttpResponse response = sendPost(url(), oauthToken, rootJson(invalidNestedId), null)) {
            assertInvalidNested(response, "");
        }
    }

    @Test
    void createEntities_invalidReference_validationFails() throws Exception {
        String json = "[" + rootJson(invalidNestedId) + "]";
        try (CloseableHttpResponse response = sendPost(url(), oauthToken, json, null)) {
            assertInvalidNested(response, "entities[0]");
        }
    }

    @Test
    void updateEntity_validReference_updated() throws Exception {
        insertRoot(validNestedId);
        try (CloseableHttpResponse response = sendPut(url() + "/" + rootId, oauthToken, rootJson(otherValidNestedId), null)) {
            assertEquals(HttpStatus.SC_OK, statusCode(response));
        }
        assertEquals(otherValidNestedId, loadNestedId());
    }

    @Test
    void updateEntity_validatedAttributeNotInJson_updated() throws Exception {
        insertRoot(validNestedId);
        String json = "{\"nestedEntity\": {\"id\": \"" + otherValidNestedId + "\"}}";
        try (CloseableHttpResponse response = sendPut(url() + "/" + rootId, oauthToken, json, null)) {
            assertEquals(HttpStatus.SC_OK, statusCode(response));
        }
        assertEquals(otherValidNestedId, loadNestedId());
    }

    private void assertInvalidNested(CloseableHttpResponse response, String path) throws Exception {
        assertEquals(HttpStatus.SC_BAD_REQUEST, statusCode(response));
        ReadContext ctx = parseResponse(response);
        assertEquals("Invalid nested entity code", ctx.read("$[0].message"));
        assertEquals(path, ctx.read("$[0].path"));
    }

    private String url() {
        return baseUrl + "/entities/rest_RootEntity";
    }

    private String rootJson(UUID nestedId) throws Exception {
        return getFileContent("rootEntity.json",
                Map.of("$ROOT_ID$", rootId.toString(), "$NESTED_ID$", nestedId.toString()));
    }

    private void insertNested(UUID id, String code) {
        jdbcTemplate.update("insert into REST_NESTED_ENTITY (ID, NAME, CODE) values (?, ?, ?)", id, "Nested", code);
    }

    private void insertRoot(UUID nestedId) {
        jdbcTemplate.update("insert into REST_ROOT_ENTITY (ID, NAME, NESTED_ENTITY_ID) values (?, ?, ?)",
                rootId, "Root 1", nestedId);
    }

    private UUID loadNestedId() {
        return jdbcTemplate.queryForObject("select NESTED_ENTITY_ID from REST_ROOT_ENTITY where ID = ?",
                UUID.class, rootId);
    }
}
