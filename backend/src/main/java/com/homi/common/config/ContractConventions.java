package com.homi.common.config;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.JavaType;
import io.swagger.v3.core.converter.AnnotatedType;
import io.swagger.v3.core.converter.ModelConverter;
import io.swagger.v3.core.converter.ModelConverterContext;
import io.swagger.v3.core.util.Json;
import io.swagger.v3.oas.models.media.Schema;
import jakarta.annotation.Nullable;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Makes the OpenAPI schemas say exactly what the JSON contains (API.md §2.2), so the generated
 * frontend types are precise (ARCHITECTURE.md §5.1):
 *
 * <ul>
 *   <li><b>Responses</b> always contain every field, so every property is {@code required}, except
 *       fields annotated {@code @JsonInclude(NON_NULL)}, which are omitted when empty (e.g. a
 *       Member's {@code inviteCode}).</li>
 *   <li>Fields annotated {@code @Nullable}, and {@code Optional} request fields (PATCH "send null to
 *       clear"), are {@code nullable}, so they become {@code T | null}.</li>
 *   <li>Request classes (named {@code *Request}) keep the {@code required} list from Bean Validation.</li>
 * </ul>
 *
 * Applies to the modules that follow the convention ({@link #PACKAGES}); a module opts in by
 * annotating its nullable response fields and adding its package here.
 */
@Component
class ContractConventions implements ModelConverter {

    static final List<String> PACKAGES = List.of("com.homi.common.", "com.homi.accounts.", "com.homi.household.",
            "com.homi.tasks.", "com.homi.homecare.", "com.homi.notifications.", "com.homi.wardrobe.",
            "com.homi.devices.", "com.homi.intelligence.", "com.homi.pantry.", "com.homi.recipes.",
            "com.homi.shopping.", "com.homi.voice.");

    @Override
    public Schema resolve(AnnotatedType type, ModelConverterContext context, Iterator<ModelConverter> chain) {
        if (!chain.hasNext()) {
            return null;
        }
        Schema<?> resolved = chain.next().resolve(type, context, chain);
        if (resolved == null) {
            return null;
        }
        JavaType javaType = Json.mapper().constructType(type.getType());
        Class<?> javaClass = javaType.getRawClass();
        if (!followsConvention(javaClass)) {
            return resolved;
        }
        Schema<?> model = resolved.get$ref() == null ? resolved
                : context.getDefinedModels().get(resolved.get$ref().substring(resolved.get$ref().lastIndexOf('/') + 1));
        if (model != null && model.getProperties() != null) {
            apply(model, javaClass);
        }
        return resolved;
    }

    private static boolean followsConvention(Class<?> javaClass) {
        String name = javaClass.getName();
        return !javaClass.isEnum() && PACKAGES.stream().anyMatch(name::startsWith);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void apply(Schema<?> model, Class<?> javaClass) {
        boolean isRequest = javaClass.getSimpleName().endsWith("Request");
        Set<String> required = new LinkedHashSet<>(model.getRequired() == null ? List.of() : model.getRequired());
        Map<String, Schema> properties = (Map) model.getProperties();
        for (Map.Entry<String, Schema> property : properties.entrySet()) {
            Optional<Field> field = field(javaClass, property.getKey());
            if (field.map(ContractConventions::isNullable).orElse(false)) {
                property.setValue(nullable(property.getValue()));
            }
            if (!isRequest && !field.map(ContractConventions::isOmittedWhenNull).orElse(false)) {
                required.add(property.getKey());
            }
        }
        model.setRequired(required.isEmpty() ? null : new ArrayList<>(required));
    }

    private static boolean isNullable(Field field) {
        return field.isAnnotationPresent(Nullable.class) || field.getType() == Optional.class;
    }

    private static boolean isOmittedWhenNull(Field field) {
        JsonInclude include = field.getAnnotation(JsonInclude.class);
        return include != null && include.value() != JsonInclude.Include.ALWAYS;
    }

    /** A {@code $ref} cannot carry {@code nullable} next to it in OpenAPI 3.0, so it is wrapped in {@code allOf}. */
    @SuppressWarnings("rawtypes")
    private static Schema nullable(Schema property) {
        if (property.get$ref() == null) {
            property.setNullable(true);
            return property;
        }
        Schema wrapper = new Schema<>().allOf(List.of(new Schema<>().$ref(property.get$ref())));
        // The name is the property's key when this model is flattened into another one (@JsonUnwrapped)
        wrapper.setName(property.getName());
        wrapper.setNullable(true);
        wrapper.setDescription(property.getDescription());
        return wrapper;
    }

    private static Optional<Field> field(Class<?> javaClass, String name) {
        for (Class<?> current = javaClass; current != null && current != Object.class;
             current = current.getSuperclass()) {
            try {
                return Optional.of(current.getDeclaredField(name));
            } catch (NoSuchFieldException notHere) {
                // keep looking in the superclass
            }
        }
        return Optional.empty();
    }
}
