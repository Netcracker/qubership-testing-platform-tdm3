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

package org.qubership.atp.tdm.exceptions.internal;

import static java.lang.String.format;

import java.util.List;

import org.qubership.atp.tdm.exceptions.TdmInternalException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(value = HttpStatus.INTERNAL_SERVER_ERROR, reason = "TDM-0012")
public class TdmSearchColumnException extends TdmInternalException {

    public static final String DEFAULT_MESSAGE = "Column with name: %s was not found.";

    public static final String NOT_FOUND_IN_TABLE_MESSAGE =
            "Column with name: %s was not found in the table [%s]. Columns of the table: %s.";

    public TdmSearchColumnException(String columnName) {
        super(format(DEFAULT_MESSAGE, columnName));
    }

    public TdmSearchColumnException(String columnName, String tableName, List<String> tableColumns) {
        super(format(NOT_FOUND_IN_TABLE_MESSAGE, columnName, tableName, String.join(", ", tableColumns)));
    }
}
