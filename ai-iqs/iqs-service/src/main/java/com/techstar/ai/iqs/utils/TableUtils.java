package com.techstar.ai.iqs.utils;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.techstar.ai.rag.tools.db.ColumnInfo;
import com.techstar.ai.rag.tools.db.TableInfo;

import java.util.List;

public class TableUtils {

    private static JSONObject TaleToJson(TableInfo tableInfo) {
        // Create the root JSON object
        JSONObject root = new JSONObject();
        root.put("table_name", tableInfo.getName());

        // Create the fields array
        JSONArray fieldsArray = new JSONArray();
        for (ColumnInfo column : tableInfo.getFields()) {
            JSONObject field = new JSONObject();
            field.put("name", column.getName());
            field.put("current_comment", ""); // Set current_comment to empty string
            field.put("dataType", column.getDataType());
            field.put("length", column.getLength());
            field.put("precision", column.getPrecision());
            field.put("idx", column.getIdx());
            field.put("primaryKey", column.isPrimaryKey());
            fieldsArray.add(field);
        }

        root.put("fields", fieldsArray);
        return root;
    }

    public static String TableToJsonString(TableInfo tableInfo) {
        // Create the root JSON object
        JSONObject root = TaleToJson(tableInfo);
        return root.toJSONString();
    }

    public static JSONArray TablesToJsons(List<TableInfo> tableInfos) {
        JSONArray root = new JSONArray();
        for (TableInfo tableInfo : tableInfos) {
            JSONObject  obj = TaleToJson(tableInfo);
            root.add(obj);
        }
        return root;
    }

    public static String TablesToJsonString(List<TableInfo> tableInfos) {
        if(tableInfos ==null || tableInfos.isEmpty() )
            return "";

        JSONArray root = TablesToJsons(tableInfos);
        return root.toString();
    }
}
