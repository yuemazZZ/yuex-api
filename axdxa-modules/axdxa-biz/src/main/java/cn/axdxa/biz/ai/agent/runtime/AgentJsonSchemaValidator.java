package cn.axdxa.biz.ai.agent.runtime;

import com.fasterxml.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 轻量 JSON Schema 校验器（仅支持智能体输出常用的 JSON Schema 子集）
 *
 * <p>支持：type / properties / required / items / enum / additionalProperties / description /
 * minLength / maxLength / minimum / maximum / minItems / maxItems。未知关键字忽略，
 * 不引入额外依赖；复杂特性（oneOf / $ref 等）本期不支持。</p>
 *
 * @author axdxa
 * @date 2026-12-22
 */
public final class AgentJsonSchemaValidator {

    /** 支持的 JSON 数据类型 */
    private static final Set<String> TYPES = Set.of("object", "array", "string", "number", "integer", "boolean", "null");

    /**
     * 工具类私有构造
     */
    private AgentJsonSchemaValidator() {
        throw new UnsupportedOperationException("工具类不允许实例化");
    }

    /**
     * 校验 Schema 定义本身是否合法（根节点必须为 object）
     *
     * @param schema Schema 节点
     * @return 错误信息列表；为空表示合法
     */
    public static List<String> validateSchemaDefinition(JsonNode schema) {
        List<String> errors = new ArrayList<>();
        if (schema == null || !schema.isObject()) {
            errors.add("Schema 必须是 JSON 对象");
            return errors;
        }
        checkSchemaNode(schema, "$", errors);
        if (schema.has("type")) {
            JsonNode type = schema.get("type");
            boolean isObject = (type.isTextual() && "object".equals(type.asText()))
                || (type.isArray() && containsText(type, "object"));
            if (!isObject) {
                errors.add("$: 根节点 type 必须为 object");
            }
        } else {
            errors.add("$: 缺少 type，根节点必须为 object");
        }
        return errors;
    }

    /**
     * 校验数据是否符合 Schema
     *
     * @param schema Schema 节点
     * @param data   待校验数据
     * @return 错误信息列表；为空表示通过
     */
    public static List<String> validate(JsonNode schema, JsonNode data) {
        List<String> errors = new ArrayList<>();
        if (schema == null || schema.isNull() || schema.isMissingNode()) {
            errors.add("Schema 为空，无法校验");
            return errors;
        }
        validateNode(schema, data, "$", errors, 0);
        return errors;
    }

    /**
     * 递归校验 Schema 节点定义
     *
     * @param node   Schema 节点
     * @param path   当前路径
     * @param errors 错误收集列表
     */
    private static void checkSchemaNode(JsonNode node, String path, List<String> errors) {
        if (!node.isObject()) {
            errors.add(path + ": Schema 节点必须是对象");
            return;
        }
        if (node.has("type")) {
            JsonNode type = node.get("type");
            if (type.isTextual()) {
                if (!TYPES.contains(type.asText())) {
                    errors.add(path + ": 不支持的 type " + type.asText());
                }
            } else if (type.isArray()) {
                for (JsonNode item : type) {
                    if (!item.isTextual() || !TYPES.contains(item.asText())) {
                        errors.add(path + ": type 数组含不支持的类型");
                    }
                }
            } else {
                errors.add(path + ": type 必须是字符串或字符串数组");
            }
        }
        if (node.has("properties")) {
            JsonNode properties = node.get("properties");
            if (!properties.isObject()) {
                errors.add(path + ".properties 必须是对象");
            } else {
                Iterator<Map.Entry<String, JsonNode>> it = properties.fields();
                while (it.hasNext()) {
                    Map.Entry<String, JsonNode> entry = it.next();
                    checkSchemaNode(entry.getValue(), path + ".properties." + entry.getKey(), errors);
                }
            }
        }
        if (node.has("required")) {
            JsonNode required = node.get("required");
            if (!required.isArray()) {
                errors.add(path + ".required 必须是字符串数组");
            } else {
                for (JsonNode item : required) {
                    if (!item.isTextual()) {
                        errors.add(path + ".required 必须是字符串数组");
                        break;
                    }
                }
            }
        }
        if (node.has("items")) {
            JsonNode items = node.get("items");
            if (items.isArray()) {
                errors.add(path + ".items 不支持数组形式（元组校验）");
            } else {
                checkSchemaNode(items, path + ".items", errors);
            }
        }
        if (node.has("enum") && !node.get("enum").isArray()) {
            errors.add(path + ".enum 必须是数组");
        }
        if (node.has("additionalProperties")) {
            JsonNode ap = node.get("additionalProperties");
            if (!ap.isBoolean()) {
                checkSchemaNode(ap, path + ".additionalProperties", errors);
            }
        }
        checkNumberKeyword(node, path, "minLength", errors);
        checkNumberKeyword(node, path, "maxLength", errors);
        checkNumberKeyword(node, path, "minimum", errors);
        checkNumberKeyword(node, path, "maximum", errors);
        checkNumberKeyword(node, path, "minItems", errors);
        checkNumberKeyword(node, path, "maxItems", errors);
    }

    /**
     * 校验数值型约束关键字（若存在必须为数字）
     *
     * @param node   Schema 节点
     * @param path   当前路径
     * @param keyword 关键字
     * @param errors 错误收集列表
     */
    private static void checkNumberKeyword(JsonNode node, String path, String keyword, List<String> errors) {
        if (node.has(keyword) && !node.get(keyword).isNumber()) {
            errors.add(path + "." + keyword + " 必须是数字");
        }
    }

    /**
     * 校验 type 数组是否包含指定类型
     *
     * @param array 数组节点
     * @param text  类型名
     * @return 是否包含
     */
    private static boolean containsText(JsonNode array, String text) {
        for (JsonNode item : array) {
            if (item.isTextual() && text.equals(item.asText())) {
                return true;
            }
        }
        return false;
    }

    /**
     * 校验单个数据节点
     *
     * @param schema Schema 节点
     * @param data   数据节点
     * @param path   数据路径（用于错误信息）
     * @param errors 错误收集列表
     * @param depth  递归深度
     */
    private static void validateNode(JsonNode schema, JsonNode data, String path, List<String> errors, int depth) {
        if (depth > 20) {
            errors.add(path + ": 结构嵌套过深");
            return;
        }
        // 1. type 校验
        JsonNode type = schema.get("type");
        if (type != null) {
            if (type.isTextual()) {
                if (!matchesType(type.asText(), data)) {
                    errors.add(path + ": 类型应为 " + type.asText());
                    return;
                }
            } else if (type.isArray()) {
                boolean matched = false;
                for (JsonNode item : type) {
                    if (item.isTextual() && matchesType(item.asText(), data)) {
                        matched = true;
                        break;
                    }
                }
                if (!matched) {
                    errors.add(path + ": 类型不在允许范围 " + type);
                    return;
                }
            }
        }
        // 2. enum 校验
        if (schema.has("enum") && schema.get("enum").isArray()) {
            boolean matched = false;
            for (JsonNode item : schema.get("enum")) {
                if (item.equals(data)) {
                    matched = true;
                    break;
                }
            }
            if (!matched) {
                errors.add(path + ": 取值不在 enum 范围内");
            }
        }
        // 3. object 子项
        if (data != null && data.isObject()) {
            JsonNode required = schema.get("required");
            if (required != null && required.isArray()) {
                for (JsonNode name : required) {
                    if (name.isTextual() && !data.has(name.asText())) {
                        errors.add(path + ": 缺少必填字段 " + name.asText());
                    }
                }
            }
            JsonNode properties = schema.get("properties");
            if (properties != null && properties.isObject()) {
                Iterator<Map.Entry<String, JsonNode>> it = properties.fields();
                while (it.hasNext()) {
                    Map.Entry<String, JsonNode> entry = it.next();
                    if (data.has(entry.getKey())) {
                        validateNode(entry.getValue(), data.get(entry.getKey()), path + "." + entry.getKey(), errors, depth + 1);
                    }
                }
            }
            JsonNode additional = schema.get("additionalProperties");
            if (additional != null) {
                if (additional.isBoolean() && !additional.asBoolean()) {
                    if (properties == null || !properties.isObject()) {
                        if (data.size() > 0) {
                            errors.add(path + ": 不允许出现额外字段");
                        }
                    } else {
                        Iterator<String> names = data.fieldNames();
                        while (names.hasNext()) {
                            String name = names.next();
                            if (!properties.has(name)) {
                                errors.add(path + ": 不允许出现额外字段 " + name);
                            }
                        }
                    }
                } else if (additional.isObject()) {
                    Iterator<Map.Entry<String, JsonNode>> fields = data.fields();
                    while (fields.hasNext()) {
                        Map.Entry<String, JsonNode> field = fields.next();
                        if (properties == null || !properties.has(field.getKey())) {
                            validateNode(additional, field.getValue(), path + "." + field.getKey(), errors, depth + 1);
                        }
                    }
                }
            }
        }
        // 4. array 子项
        if (data != null && data.isArray()) {
            JsonNode items = schema.get("items");
            if (items != null && !items.isArray()) {
                for (int i = 0; i < data.size(); i++) {
                    validateNode(items, data.get(i), path + "[" + i + "]", errors, depth + 1);
                }
            }
            checkBounds(schema, "minItems", data.size(), path, errors, true);
            checkBounds(schema, "maxItems", data.size(), path, errors, false);
        }
        // 5. string 长度
        if (data != null && data.isTextual()) {
            int length = data.asText().length();
            checkBounds(schema, "minLength", length, path, errors, true);
            checkBounds(schema, "maxLength", length, path, errors, false);
        }
        // 6. number 范围
        if (data != null && data.isNumber()) {
            BigDecimal value = data.decimalValue();
            if (schema.has("minimum") && value.compareTo(schema.get("minimum").decimalValue()) < 0) {
                errors.add(path + ": 小于 minimum " + schema.get("minimum"));
            }
            if (schema.has("maximum") && value.compareTo(schema.get("maximum").decimalValue()) > 0) {
                errors.add(path + ": 大于 maximum " + schema.get("maximum"));
            }
        }
    }

    /**
     * 校验字符串长度 / 数组长度边界
     *
     * @param schema  Schema 节点
     * @param keyword 关键字
     * @param actual  实际长度
     * @param path    数据路径
     * @param errors  错误收集列表
     * @param min     是否最小边界
     */
    private static void checkBounds(JsonNode schema, String keyword, int actual, String path,
                                    List<String> errors, boolean min) {
        JsonNode bound = schema.get(keyword);
        if (bound == null || !bound.isNumber()) {
            return;
        }
        int expected = bound.asInt();
        if (min && actual < expected) {
            errors.add(path + ": 长度不能小于 " + expected);
        }
        if (!min && actual > expected) {
            errors.add(path + ": 长度不能大于 " + expected);
        }
    }

    /**
     * 数据类型是否匹配
     *
     * @param type JSON Schema 类型名
     * @param data 数据节点
     * @return 是否匹配
     */
    private static boolean matchesType(String type, JsonNode data) {
        if (data == null || data.isMissingNode()) {
            return "null".equals(type);
        }
        return switch (type) {
            case "object" -> data.isObject();
            case "array" -> data.isArray();
            case "string" -> data.isTextual();
            case "number" -> data.isNumber();
            case "integer" -> data.isIntegralNumber();
            case "boolean" -> data.isBoolean();
            case "null" -> data.isNull();
            default -> false;
        };
    }
}
