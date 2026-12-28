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

package facet.url_query_parameters.view;

import com.vaadin.flow.router.Route;
import io.jmix.core.Metadata;
import io.jmix.core.metamodel.model.MetaClass;
import io.jmix.flowui.component.checkbox.JmixCheckbox;
import io.jmix.flowui.component.combobox.EntityComboBox;
import io.jmix.flowui.component.combobox.JmixComboBox;
import io.jmix.flowui.component.datepicker.TypedDatePicker;
import io.jmix.flowui.component.radiobuttongroup.JmixRadioButtonGroup;
import io.jmix.flowui.component.select.JmixSelect;
import io.jmix.flowui.component.textfield.JmixIntegerField;
import io.jmix.flowui.component.textfield.TypedTextField;
import io.jmix.flowui.component.valuepicker.EntityPicker;
import io.jmix.flowui.facet.UrlQueryParametersFacet;
import io.jmix.flowui.model.CollectionContainer;
import io.jmix.flowui.model.InstanceContainer;
import io.jmix.flowui.view.Install;
import io.jmix.flowui.view.StandardView;
import io.jmix.flowui.view.Subscribe;
import io.jmix.flowui.view.ViewComponent;
import io.jmix.flowui.view.ViewController;
import io.jmix.flowui.view.ViewDescriptor;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import test_support.entity.sales.Customer;
import test_support.entity.sales.Order;
import test_support.entity.sales.Status;

import java.math.BigDecimal;
import java.sql.Date;

@Route("FieldUrlQueryParamsTestView")
@ViewController
@ViewDescriptor("field-url-query-params-test-view.xml")
public class FieldUrlQueryParamsTestView extends StandardView {

    @ViewComponent
    public TypedTextField<String> textField;
    @ViewComponent
    public TypedTextField<String> dependentField;
    @ViewComponent
    public TypedTextField<String> initialTextField;
    @ViewComponent
    public TypedTextField<String> boundTextField;
    @ViewComponent
    public TypedTextField<BigDecimal> decimalField;
    @ViewComponent
    public JmixIntegerField integerField;
    @ViewComponent
    public JmixCheckbox checkbox;
    @ViewComponent
    public JmixCheckbox initialCheckbox;
    @ViewComponent
    public TypedDatePicker<Date> datePicker;
    @ViewComponent
    public TypedDatePicker<Date> typedDatePicker;
    @ViewComponent
    public JmixSelect<Status> statusSelect;
    @ViewComponent
    public JmixComboBox<MetaClass> customTypeComboBox;
    @ViewComponent
    public EntityPicker<Customer> customerPicker;
    @ViewComponent
    public EntityComboBox<Customer> customerComboBox;
    @ViewComponent
    public JmixSelect<Customer> customerSelect;
    @ViewComponent
    public JmixRadioButtonGroup<Customer> customerRadio;

    @ViewComponent
    public InstanceContainer<Order> orderDc;
    @ViewComponent
    public CollectionContainer<Customer> customersDc;
    @ViewComponent
    public UrlQueryParametersFacet urlQueryParameters;

    @Autowired
    protected Metadata metadata;

    @Subscribe
    public void onInit(InitEvent event) {
        orderDc.setItem(metadata.create(Order.class));
        customTypeComboBox.setItems(metadata.getClasses());

        dependentField.setValue("dependent");
        textField.addValueChangeListener(e -> dependentField.clear());

        initialTextField.setValue("initial");
        initialCheckbox.setValue(true);
        integerField.setValue(1);
        decimalField.setTypedValue(new BigDecimal("0.12345"));
        statusSelect.setValue(Status.OK);
        customTypeComboBox.setValue(metadata.getClass(Customer.class));
    }

    @Install(to = "urlQueryParameters.customTypeBinder", subject = "serializer")
    public String customTypeSerializer(MetaClass metaClass) {
        return metaClass.getName();
    }

    @Nullable
    @Install(to = "urlQueryParameters.customTypeBinder", subject = "deserializer")
    public MetaClass customTypeDeserializer(String name) {
        return metadata.findClass(name);
    }
}
