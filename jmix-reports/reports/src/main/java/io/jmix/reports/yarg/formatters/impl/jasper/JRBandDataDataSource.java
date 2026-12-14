/*
 * Copyright 2013 Haulmont
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License. You may obtain a copy of
 * the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS, WITHOUT
 * WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied. See the
 * License for the specific language governing permissions and limitations under
 * the License.
 */

package io.jmix.reports.yarg.formatters.impl.jasper;

import io.jmix.reports.yarg.structure.BandData;
import net.sf.jasperreports.engine.JRDataSource;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JRField;
import org.jspecify.annotations.Nullable;

import java.util.*;

/**
 * Provides bypass of BandData tree.
 */
public class JRBandDataDataSource implements JRDataSource {
    protected BandData root;
    protected BandData currentBand;
    protected Iterator<BandData> currentIterator;
    protected Map<BandData, Iterator<BandData>> visitedBands = new HashMap<>();
    protected Set<BandData> readBands = new HashSet<>();
    protected FieldValueFormatter fieldValueFormatter;

    /**
     * Accepts root element.
     * Goes down one level because root must not have elements.
     *
     * @param root of the tree
     */
    public JRBandDataDataSource(BandData root) {
        this(root, (band, field, value) -> value);
    }

    /**
     * Accepts root element and the formatter that converts each field value before it is passed to the report.
     *
     * @param root                of the tree
     * @param fieldValueFormatter converts field values, including those of sub data sources
     */
    public JRBandDataDataSource(BandData root, FieldValueFormatter fieldValueFormatter) {
        this.root = root;
        this.fieldValueFormatter = fieldValueFormatter;
        currentIterator = root.getChildrenList().iterator();
        visitedBands.put(root, currentIterator);
        currentBand = root;
    }

    /**
     * Maintains visitedBands to continue bypass on the same
     * level after return from deeper level of hierarchy.
     * Creates iterator for each level.
     */
    @Override
    public boolean next() throws JRException {
        if (currentBand == null)
            return false;

        List<BandData> children = currentBand.getChildrenList();

        if (children != null && !children.isEmpty() && !visitedBands.containsKey(currentBand)) {
            currentIterator = children.iterator();
            visitedBands.put(currentBand, currentIterator);
        } else if (currentIterator == null) {
            currentIterator = Collections.singletonList(currentBand).iterator();
        }

        if (currentIterator.hasNext()) {
            currentBand = currentIterator.next();
            if (readBands.contains(currentBand) || currentBand.getData().isEmpty())
                return next();

            return true;
        } else {
            BandData parentBand = currentBand.getParentBand();
            currentBand = parentBand;
            currentIterator = visitedBands.get(parentBand);

            if (parentBand == null || parentBand.equals(root))
                return false;

            return next();
        }
    }

    @Override
    public Object getFieldValue(JRField jrField) throws JRException {
        Object value = null;

        if (currentBand != null && currentBand.getData() != null) {
            value = fieldValueFormatter.format(currentBand, jrField, currentBand.getData().get(jrField.getName()));
        }

        readBands.add(currentBand);
        return value;
    }

    /**
     * Search for first level children band with specified name
     * and return new datasource with this band as root element.
     */
    public JRBandDataDataSource subDataSource(String bandName) {
        if (containsVisitedBand(bandName))
            return null;

        BandData newParentBand = createNewBand(bandName);

        currentBand = root;
        currentIterator = root.getChildrenList().iterator();
        visitedBands.put(root, currentIterator);

        return new JRBandDataDataSource(newParentBand, fieldValueFormatter);
    }

    protected BandData createNewBand(String bandName) {
        BandData newParentBand = new BandData(bandName);
        List<BandData> childrenList = root.getChildrenByName(bandName);
        root.getChildrenBands().remove(bandName);
        newParentBand.addChildren(childrenList);
        childrenList.forEach(childBand -> childBand.setParentBand(newParentBand));

        visitedBands.put(newParentBand, newParentBand.getChildrenList().iterator());
        return newParentBand;
    }

    protected boolean containsVisitedBand(String bandName) {
        for (Map.Entry<BandData, Iterator<BandData>> entry : visitedBands.entrySet()) {
            if (entry.getKey().getName().equals(bandName))
                return true;
        }

        return false;
    }

    /**
     * Converts the value of a band field before it is passed to the report.
     */
    @FunctionalInterface
    public interface FieldValueFormatter {

        /**
         * @param band  the band that holds the value
         * @param field the report field the value is requested for
         * @param value the value of the band field
         * @return the value to pass to the report
         */
        @Nullable
        Object format(BandData band, JRField field, @Nullable Object value);
    }
}
