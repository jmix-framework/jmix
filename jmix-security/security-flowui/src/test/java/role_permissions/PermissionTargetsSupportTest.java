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

package role_permissions;

import io.jmix.flowui.testassist.FlowuiTestAssistConfiguration;
import io.jmix.flowui.testassist.UiTest;
import io.jmix.securityflowui.view.resourcerole.permission.EntityTarget;
import io.jmix.securityflowui.view.resourcerole.permission.PermissionTargetsSupport;
import io.jmix.securityflowui.view.resourcerole.permission.ViewTargetNode;
import io.jmix.securityflowui.view.resourcerole.permission.ViewTargetNode.Kind;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import test_support.SecurityFlowuiTestConfiguration;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;

@UiTest(viewBasePackages = {"io.jmix.securityflowui.view", "test_support.view"})
@SpringBootTest(classes = {SecurityFlowuiTestConfiguration.class, FlowuiTestAssistConfiguration.class})
public class PermissionTargetsSupportTest {

    @Autowired
    PermissionTargetsSupport targetsSupport;

    @Test
    void getEntityTargets_embeddableFlagged() {
        List<EntityTarget> targets = targetsSupport.getEntityTargets();

        assertThat(findEntity(targets, "test_Address").embeddable()).isTrue();
        assertThat(findEntity(targets, "test_User").embeddable()).isFalse();
    }

    @Test
    void getEntityTargets_currentProjectFlagged() {
        List<EntityTarget> targets = targetsSupport.getEntityTargets();

        assertThat(findEntity(targets, "test_User").currentProject()).isTrue();
        assertThat(findEntity(targets, "test_Address").currentProject()).isTrue();
        assertThat(findEntity(targets, "sec_ResourceRoleEntity").currentProject()).isFalse();
        // A module of its own, outside the application's base package, as a third-party add-on.
        assertThat(findEntity(targets, "testaddon_Item").currentProject()).isFalse();
    }

    @Test
    void getEntityTargets_replacedOriginalNotListed() {
        List<EntityTarget> targets = targetsSupport.getEntityTargets();

        assertThat(targets)
                .extracting(target -> target.metaClass().getName())
                .contains("test_ExtItem")
                .doesNotContain("test_BaseItem");
    }

    @Test
    void getViewTree_roleDetailUnderSecurityFlowuiModuleAndItsEntity() {
        List<ViewTargetNode> path = pathTo(targetsSupport.getViewTree(),
                node -> node.getKind() == Kind.VIEW && "sec_ResourceRoleModel.detail".equals(node.getViewId()));

        assertThat(path)
                .extracting(ViewTargetNode::getKind)
                .containsExactly(Kind.OTHER_SECTION, Kind.MODULE, Kind.ENTITY, Kind.VIEW);
        assertThat(path.get(1).getTitle()).isEqualTo("io.jmix.securityflowui");
        assertThat(path.get(2).getPath()).isEqualTo("other/io.jmix.securityflowui/sec_ResourceRoleModel");
    }

    EntityTarget findEntity(List<EntityTarget> targets, String name) {
        return targets.stream()
                .filter(target -> target.metaClass().getName().equals(name))
                .findFirst()
                .orElseThrow();
    }

    List<ViewTargetNode> pathTo(List<ViewTargetNode> nodes, Predicate<ViewTargetNode> predicate) {
        for (ViewTargetNode node : nodes) {
            if (predicate.test(node)) {
                return new ArrayList<>(List.of(node));
            }
            List<ViewTargetNode> path = pathTo(node.getChildren(), predicate);
            if (!path.isEmpty()) {
                path.add(0, node);
                return path;
            }
        }
        return new ArrayList<>();
    }
}
