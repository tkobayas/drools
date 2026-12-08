/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.drools.quarkus.ruleunit.test.hotreload;

import java.util.List;

import io.quarkus.test.QuarkusDevModeTest;
import io.restassured.http.ContentType;
import org.jboss.shrinkwrap.api.ShrinkWrap;
import org.jboss.shrinkwrap.api.spec.JavaArchive;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

public class RuleUnitHotReloadIT {

    private static final String PACKAGE = "org.drools.quarkus.ruleunit.test.hotreload";
    private static final String FOLDER = PACKAGE.replace('.', '/');
    private static final String RESOURCE_FILE = FOLDER + "/rules.drl";
    private static final String HTTP_TEST_PORT = "65535";

    @RegisterExtension
    final static QuarkusDevModeTest test = new QuarkusDevModeTest().setArchiveProducer(
            () -> ShrinkWrap.create(JavaArchive.class)
                    .addAsResource(FOLDER + "/rules.txt", RESOURCE_FILE)
                    .addClass(SimpleUnit.class)
                    .addClass(RuleUnitEndpoint.class)
    );

    @Test
    public void testRuleUnitSurvivesHotReload() {
        List<String> results = executeRuleUnit("Mario");
        assertThat(results).containsExactly("Hello Mario");

        // Modify the DRL to trigger a Quarkus dev-mode restart.
        // The restart creates a new ClassLoader, so the SimpleUnit class
        // will be loaded by a different ClassLoader than before.
        // Without the ClassLoader-aware cache fix in RuleUnitProviderImpl,
        // the stale cached RuleUnit (from the old ClassLoader) would cause
        // ClassCastException on the next request.
        test.modifyResourceFile(RESOURCE_FILE, s -> s.replace("length > 2", "length > 1"));

        results = executeRuleUnit("Luigi");
        assertThat(results).containsExactly("Hello Luigi");
    }

    private List<String> executeRuleUnit(String input) {
        return given()
                .baseUri("http://localhost:" + HTTP_TEST_PORT)
                .contentType(ContentType.JSON)
                .accept(ContentType.JSON)
                .body("[\"" + input + "\"]")
                .when()
                .post("/rule-unit")
                .then()
                .statusCode(200)
                .extract()
                .<List<String>>as(List.class);
    }
}
