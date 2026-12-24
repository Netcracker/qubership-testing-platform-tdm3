/*
 *  Copyright 2024-2025 NetCracker Technology Corporation
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *       http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */

package org.qubership.atp.tdm.repo.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.qubership.atp.tdm.AbstractTestDataTest;
import org.qubership.atp.tdm.exceptions.internal.TdmSearchColumnException;
import org.qubership.atp.tdm.exceptions.internal.TdmSearchTableException;
import org.qubership.atp.tdm.model.table.OrderType;
import org.qubership.atp.tdm.model.table.TestDataTable;
import org.qubership.atp.tdm.model.table.TestDataTableFilter;
import org.qubership.atp.tdm.model.table.TestDataTableOrder;
import org.qubership.atp.tdm.utils.TestDataTableConvertor;

/**
 * A column name a request supplies must name a column of the storage table. The failure names the
 * rejected column and lists the table's columns, and a table name the catalog does not have is
 * answered with the table-not-found error, not with a database grammar error or an NPE.
 */
class TestDataTableUnknownColumnTest extends AbstractTestDataTest {

    private static final String SIM = "8901260720040140811";

    private String tableName;

    @BeforeEach
    void createTable() {
        tableName = TestDataTableConvertor.generateTestDataTableName();
        createTestDataTable(tableName);
    }

    @AfterEach
    void dropTable() {
        deleteTestDataTableIfExists(tableName);
    }

    @Test
    void getTestData_filterColumnWithWrongCase_namesColumnAndTableColumns() {
        TdmSearchColumnException exception = assertThrows(TdmSearchColumnException.class,
                () -> testDataTableRepository.getTestData(false, tableName, null, null,
                        filterBy("status", SIM), null));

        assertNamesColumnAndTableColumns(exception, "status", "Status");
    }

    @Test
    void getTestData_filterColumnWithExactCase_returnsTheTable() {
        TestDataTable table = testDataTableRepository.getTestData(false, tableName, null, null,
                filterBy("Status", "52"), null);

        assertFalse(table.getData().isEmpty(), "the row with Status 52 must be returned");
    }

    @Test
    void getTestData_orderColumnWithWrongCase_namesColumnAndTableColumns() {
        TestDataTableOrder order = new TestDataTableOrder("status", OrderType.ASC);

        TdmSearchColumnException exception = assertThrows(TdmSearchColumnException.class,
                () -> testDataTableRepository.getTestData(false, tableName, null, null, null, order));

        assertNamesColumnAndTableColumns(exception, "status", "Status");
    }

    @Test
    void getTestDataMultiple_filterColumnWithWrongCase_namesColumnAndTableColumns() {
        TdmSearchColumnException exception = assertThrows(TdmSearchColumnException.class,
                () -> testDataTableRepository.getTestDataMultiple(tableName, filterBy("status", SIM)));

        assertNamesColumnAndTableColumns(exception, "status", "Status");
    }

    @Test
    void getTestDataByColumnNames_columnWithWrongCase_namesColumnAndTableColumns() {
        TdmSearchColumnException exception = assertThrows(TdmSearchColumnException.class,
                () -> testDataTableRepository.getTestData(tableName,
                        Collections.singletonList("Sim"), null));

        assertNamesColumnAndTableColumns(exception, "Sim", "sim");
    }

    @Test
    void updateRows_filterColumnWithWrongCase_namesColumnAndTableColumns() {
        Map<String, String> data = Collections.singletonMap("environment", "changed");

        TdmSearchColumnException exception = assertThrows(TdmSearchColumnException.class,
                () -> testDataTableRepository.updateRows(tableName, filterBy("SIM", SIM), data));

        assertNamesColumnAndTableColumns(exception, "SIM", "sim");
    }

    @Test
    void updateRows_setColumnWithWrongCase_namesColumnAndTableColumns() {
        TdmSearchColumnException exception = assertThrows(TdmSearchColumnException.class,
                () -> testDataTableRepository.updateRows(tableName, filterBy("sim", SIM),
                        Collections.singletonMap("partner", "changed")));

        assertNamesColumnAndTableColumns(exception, "partner", "Partner");
    }

    @Test
    void addInfoToRow_filterColumnWithWrongCase_namesColumnAndTableColumns() {
        Map<String, String> data = Collections.singletonMap("environment", "appended");

        TdmSearchColumnException exception = assertThrows(TdmSearchColumnException.class,
                () -> testDataTableRepository.addInfoToRow(tableName, filterBy("SIM", SIM), data));

        assertNamesColumnAndTableColumns(exception, "SIM", "sim");
    }

    @Test
    void addInfoToRow_setColumnWithWrongCase_namesColumnAndTableColumns() {
        TdmSearchColumnException exception = assertThrows(TdmSearchColumnException.class,
                () -> testDataTableRepository.addInfoToRow(tableName, filterBy("sim", SIM),
                        Collections.singletonMap("partner", "appended")));

        assertNamesColumnAndTableColumns(exception, "partner", "Partner");
    }

    @Test
    void getColumnDistinctValues_columnWithWrongCase_namesColumnAndTableColumns() {
        TdmSearchColumnException exception = assertThrows(TdmSearchColumnException.class,
                () -> testDataTableRepository.getColumnDistinctValues(tableName, "status", null));

        assertNamesColumnAndTableColumns(exception, "status", "Status");
    }

    @Test
    void getColumnDistinctValuesCount_columnWithWrongCase_namesColumnAndTableColumns() {
        TdmSearchColumnException exception = assertThrows(TdmSearchColumnException.class,
                () -> testDataTableRepository.getColumnDistinctValuesCount(tableName, "status",
                        "varchar", null));

        assertNamesColumnAndTableColumns(exception, "status", "Status");
    }

    @Test
    void getFirstRecordFromDataStorageTable_columnWithWrongCase_namesColumnAndTableColumns() {
        TdmSearchColumnException exception = assertThrows(TdmSearchColumnException.class,
                () -> testDataTableRepository.getFirstRecordFromDataStorageTable(tableName, "status"));

        assertNamesColumnAndTableColumns(exception, "status", "Status");
    }

    @Test
    void getFirstRecordFromDataStorageTable_columnWithExactCase_returnsTheFirstRecord() {
        String firstRecord = testDataTableRepository.getFirstRecordFromDataStorageTable(tableName, "Status");

        assertEquals("51", firstRecord, "getFirstRecordFromDataStorageTable(tableName, \"Status\")");
    }

    @Test
    void updateLastUsage_tableWithoutCatalogEntry_namesTable() {
        String absentTableName = TestDataTableConvertor.generateTestDataTableName();

        TdmSearchTableException exception = assertThrows(TdmSearchTableException.class,
                () -> testDataTableRepository.updateLastUsage(absentTableName));

        assertTrue(exception.getMessage().contains(absentTableName),
                "the error must name the table: " + exception.getMessage());
    }

    @Test
    void getTestData_tableNotInStorage_namesTable() {
        String absentTableName = TestDataTableConvertor.generateTestDataTableName();

        TdmSearchTableException exception = assertThrows(TdmSearchTableException.class,
                () -> testDataTableRepository.getTestData(false, absentTableName, null, null,
                        filterBy("sim", SIM), null));

        assertTrue(exception.getMessage().contains(absentTableName),
                "the error must name the table: " + exception.getMessage());
    }

    private static List<TestDataTableFilter> filterBy(String column, String value) {
        return Collections.singletonList(
                new TestDataTableFilter(column, "equals", Collections.singletonList(value), true));
    }

    private static void assertNamesColumnAndTableColumns(TdmSearchColumnException exception,
                                                         String rejectedColumn,
                                                         String realColumn) {
        String message = String.valueOf(exception.getMessage());
        assertTrue(message.contains(rejectedColumn),
                "the error must name the rejected column: " + message);
        assertTrue(message.contains("Columns of the table:") && message.contains(realColumn),
                "the error must list the table's columns: " + message);
    }
}
