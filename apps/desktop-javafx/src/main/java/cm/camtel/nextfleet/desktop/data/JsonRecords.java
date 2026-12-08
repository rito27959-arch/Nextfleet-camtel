package cm.camtel.nextfleet.desktop.data;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.lang.reflect.Constructor;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Conversion JSON ⇄ records Java par nom de composant, sans module Jackson supplémentaire : les objets de {@link Parc}
 * portent exactement les noms de champs de l'API. Types pris en charge : texte, UUID, Instant, LocalDate, BigDecimal,
 * entiers, booléens, listes (de ces types ou de records) et records imbriqués. Un champ absent vaut null (ou false / 0).
 */
public final class JsonRecords {

    private JsonRecords() { }

    public static <T extends Record> T read(JsonNode n, Class<T> type) {
        if (n == null || n.isNull() || n.isMissingNode()) return null;
        try {
            RecordComponent[] comps = type.getRecordComponents();
            Class<?>[] types = new Class<?>[comps.length];
            Object[] args = new Object[comps.length];
            for (int i = 0; i < comps.length; i++) {
                types[i] = comps[i].getType();
                args[i] = value(n.get(comps[i].getName()), comps[i].getType(), comps[i].getGenericType());
            }
            Constructor<T> c = type.getDeclaredConstructor(types);
            c.setAccessible(true);
            return c.newInstance(args);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Réponse illisible pour " + type.getSimpleName(), e);
        }
    }

    public static <T extends Record> List<T> list(JsonNode n, Class<T> type) {
        List<T> out = new ArrayList<>();
        if (n != null && n.isArray()) n.forEach(e -> out.add(read(e, type)));
        return out;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object value(JsonNode v, Class<?> t, Type generic) {
        boolean missing = v == null || v.isNull() || v.isMissingNode();
        if (t == boolean.class) return !missing && v.asBoolean();
        if (t == int.class) return missing ? 0 : v.asInt();
        if (t == long.class) return missing ? 0L : v.asLong();
        if (t == double.class) return missing ? 0d : v.asDouble();
        if (missing) return t == List.class ? List.of() : null;
        if (t == String.class) return v.asText();
        if (t == Boolean.class) return v.asBoolean();
        if (t == Integer.class) return v.asInt();
        if (t == Long.class) return v.asLong();
        if (t == Double.class) return v.asDouble();
        if (t == BigDecimal.class) return new BigDecimal(v.asText());
        if (t == UUID.class) return UUID.fromString(v.asText());
        if (t == Instant.class) return Instant.parse(v.asText());
        if (t == LocalDate.class) return LocalDate.parse(v.asText());
        if (t.isRecord()) return read(v, (Class<Record>) t);
        if (t == List.class && generic instanceof ParameterizedType p) {
            Type arg = p.getActualTypeArguments()[0];
            Class<?> el = arg instanceof Class<?> c ? c : Object.class;
            List out = new ArrayList();
            v.forEach(e -> out.add(value(e, el, el)));
            return List.copyOf(out);
        }
        return v.asText();
    }

    /** Corps de requête : paires nom / valeur ; les null sont omis, dates et identifiants en texte ISO. */
    public static ObjectNode body(ObjectMapper json, Object... kv) {
        ObjectNode b = json.createObjectNode();
        for (int i = 0; i + 1 < kv.length; i += 2) put(json, b, (String) kv[i], kv[i + 1]);
        return b;
    }

    /** Corps de requête depuis un record (mêmes noms que l'API). */
    public static ObjectNode body(ObjectMapper json, Record r) {
        ObjectNode b = json.createObjectNode();
        for (RecordComponent c : r.getClass().getRecordComponents()) {
            try {
                put(json, b, c.getName(), c.getAccessor().invoke(r));
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
        return b;
    }

    private static void put(ObjectMapper json, ObjectNode b, String k, Object v) {
        if (v == null) return;
        if (v instanceof Boolean x) b.put(k, x);
        else if (v instanceof Integer x) b.put(k, x);
        else if (v instanceof Long x) b.put(k, x);
        else if (v instanceof BigDecimal x) b.put(k, x);
        else if (v instanceof Double x) b.put(k, x);
        else if (v instanceof List<?> l) {
            ArrayNode a = b.putArray(k);
            for (Object o : l) a.add(String.valueOf(o));
        } else if (v instanceof Map<?, ?> m) {
            ObjectNode o = b.putObject(k);
            m.forEach((mk, mv) -> put(json, o, String.valueOf(mk), mv));
        } else b.put(k, String.valueOf(v));
    }
}
