/*
 * Copyright 2020 Haulmont.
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

package io.jmix.auditflowui.view.sessions;

import com.vaadin.flow.component.ClickEvent;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.renderer.Renderer;
import com.vaadin.flow.data.renderer.TextRenderer;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteAlias;
import com.vaadin.flow.server.VaadinSession;
import io.jmix.audit.UserSessions;
import io.jmix.audit.entity.EntityLogItem;
import io.jmix.audit.entity.UserSession;
import io.jmix.auditflowui.sessions.SessionInvalidationSupport;
import io.jmix.core.LoadContext;
import io.jmix.core.Messages;
import io.jmix.core.Sort;
import io.jmix.core.entity.EntityValues;
import io.jmix.flowui.Notifications;
import io.jmix.flowui.component.datepicker.TypedDatePicker;
import io.jmix.flowui.component.grid.DataGrid;
import io.jmix.flowui.component.timepicker.TypedTimePicker;
import io.jmix.flowui.kit.action.ActionPerformedEvent;
import io.jmix.flowui.model.CollectionContainer;
import io.jmix.flowui.model.CollectionContainer.CollectionChangeEvent;
import io.jmix.flowui.model.CollectionLoader;
import io.jmix.flowui.sys.SessionHolder;
import io.jmix.flowui.view.*;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetails;

import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@RouteAlias(value = "audit/usersessions", layout = DefaultMainViewParent.class)
@Route(value = "audit/user-sessions", layout = DefaultMainViewParent.class)
@ViewController("userSession.view")
@ViewDescriptor("user-sessions-view.xml")
@LookupComponent("sessionsTable")
@DialogMode(width = "50em")
public class UserSessionsView extends StandardListView<EntityLogItem> {

    @ViewComponent
    protected DataGrid<UserSession> sessionsTable;
    @ViewComponent
    protected TextField userName;
    @ViewComponent
    protected TypedDatePicker<LocalDate> lastRequestDateFrom;
    @ViewComponent
    protected TypedTimePicker<LocalTime> lastRequestTimeFrom;
    @ViewComponent
    protected TypedDatePicker<LocalDate> lastRequestDateTo;
    @ViewComponent
    protected TypedTimePicker<LocalTime> lastRequestTimeTo;
    @ViewComponent
    protected Span sessionCount;

    @ViewComponent
    protected CollectionLoader<UserSession> userSessionsDl;

    @Autowired
    protected UserSessions userSessions;
    @Autowired
    protected Notifications notifications;
    @Autowired
    protected Messages messages;
    @Autowired
    protected SessionHolder sessionHolder;
    @Autowired(required = false)
    @Nullable
    protected SessionInvalidationSupport sessionInvalidationSupport;

    @Install(to = "userSessionsDl", target = Target.DATA_LOADER)
    protected List<UserSession> userSessionsDlLoadDelegate(LoadContext<UserSession> loadContext) {
        Stream<UserSession> sessions = userSessions.sessions();
        if (userName.getValue() != null) {
            sessions = sessions.filter(o -> o.getPrincipalName().toLowerCase().contains(userName.getValue()));
        }
        if (lastRequestDateFrom.getTypedValue() != null || lastRequestTimeFrom.getTypedValue() != null) {

            LocalDate afterDate = lastRequestDateFrom.getTypedValue() != null ? lastRequestDateFrom.getTypedValue() :
                    LocalDate.now();
            LocalTime afterTime = lastRequestTimeFrom.getTypedValue() != null ? lastRequestTimeFrom.getTypedValue() :
                    LocalTime.MIN;
            LocalDateTime afterDateTime = LocalDateTime.of(afterDate, afterTime);

            sessions = sessions.filter(o -> o.getLastRequest().after(Date
                    .from(afterDateTime.atZone(ZoneId.systemDefault()).toInstant())));
        }
        if (lastRequestDateTo.getValue() != null || lastRequestTimeTo.getTypedValue() != null) {
            LocalDate beforeDate = lastRequestDateTo.getTypedValue() != null ? lastRequestDateTo.getTypedValue() :
                    LocalDate.now();
            LocalTime beforeTime = lastRequestTimeTo.getTypedValue() != null ? lastRequestTimeTo.getTypedValue() :
                    LocalTime.MAX;
            LocalDateTime beforeDateTime = LocalDateTime.of(beforeDate, beforeTime);
            sessions = sessions.filter(o -> o.getLastRequest().before(Date
                    .from(beforeDateTime.atZone(ZoneId.systemDefault()).toInstant())));
        }
        Sort sort = userSessionsDl.getSort();
        if (sort != null) {
            for (Sort.Order order : sort.getOrders()) {
                Comparator<Object> comparator = Comparator.comparing(userSession ->
                        Objects.requireNonNull(EntityValues.getValue(userSession, order.getProperty())));
                if (order.getDirection() == Sort.Direction.DESC)
                    comparator = comparator.reversed();
                sessions = sessions.sorted(comparator);
            }
        }
        return sessions.collect(Collectors.toList());
    }

    @Subscribe(id = "userSessionsDc", target = Target.DATA_CONTAINER)
    public void onUserSessionsDcCollectionChange(final CollectionChangeEvent<UserSession> event) {
        sessionCount.setText(event.getSource().getItems().size() + "");
    }

    @Subscribe("sessionsTable.expire")
    protected void onSessionsTableExpire(ActionPerformedEvent event) {
        if (sessionsTable.getSelectedItems().isEmpty()) {
            notifications.create(messages.getMessage(UserSessionsView.class, "needSelectSession"))
                    .withType(Notifications.Type.WARNING)
                    .show();
        } else {
            for (UserSession session : sessionsTable.getSelectedItems()) {
                userSessions.invalidate(session);
                invalidateHttpSession(session);

                notifications.create(messages.formatMessage(UserSessionsView.class, "sessionInvalidated", session.getSessionId()))
                        .withType(Notifications.Type.DEFAULT)
                        .show();
                refreshDlItems();
            }
        }
    }

    @Subscribe("clearButton")
    protected void onClearButtonClick(ClickEvent<Button> event) {
        userName.clear();
        lastRequestDateFrom.clear();
        lastRequestTimeFrom.clear();
        lastRequestDateTo.clear();
        lastRequestTimeTo.clear();
        refreshDlItems();
    }

    @Subscribe("sessionsTable.refresh")
    protected void onSessionsTableRefresh(ActionPerformedEvent event) {
        refreshDlItems();
    }

    protected void refreshDlItems() {
        sessionsTable.deselectAll();
        userSessionsDl.load();
    }

    protected void invalidateHttpSession(UserSession session) {
        if (sessionInvalidationSupport != null) {
            // The HTTP session that the Vaadin session of another user refers to belongs to a finished request of
            // that user. With the Sessions add-on such a session cannot be invalidated outside of its request.
            sessionInvalidationSupport.invalidateSession(session.getSessionId());
        } else {
            invalidateVaadinSession(session);
        }
    }

    protected void invalidateVaadinSession(UserSession session) {
        UserDetails userDetails = (UserDetails) session.getPrincipal();
        Map<String, List<VaadinSession>> userSessionsMap =
                sessionHolder.getActiveSessionsForUsernames(List.of(userDetails.getUsername()));

        // The user has no Vaadin sessions if the session to invalidate is not a UI one
        List<VaadinSession> vaadinSessions = userSessionsMap.getOrDefault(userDetails.getUsername(), List.of());
        for (VaadinSession vaadinSession : vaadinSessions) {
            if (Objects.equals(vaadinSession.getSession().getId(), session.getSessionId())) {
                vaadinSession.access(vaadinSession::close);
                vaadinSession.getSession().invalidate();
                break;
            }
        }
    }

    @Supply(to = "sessionsTable.lastRequest", subject = "renderer")
    private Renderer<UserSession> sessionsTableLastRequestRenderer() {
        return new TextRenderer<>(userSession ->
                new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS").format(userSession.getLastRequest()));
    }
}
