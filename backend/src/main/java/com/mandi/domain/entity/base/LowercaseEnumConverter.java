package com.mandi.domain.entity.base;

import java.util.Locale;

import jakarta.persistence.AttributeConverter;

/**
 * Stores an enum as the lower-case text the sql/v1 CHECK constraints use:
 * {@code StockReceiptMode.ON_CONFIRM <-> 'on_confirm'}.
 *
 * <p>Every enum in {@code domain.enums} has a one-line {@code JpaConverter} subclass of this,
 * used on the entity field: {@code @Convert(converter = StockReceiptMode.JpaConverter.class)}.
 */
public abstract class LowercaseEnumConverter<E extends Enum<E>> implements AttributeConverter<E, String> {

    private final Class<E> type;

    protected LowercaseEnumConverter(Class<E> type) {
        this.type = type;
    }

    @Override
    public String convertToDatabaseColumn(E value) {
        return value == null ? null : value.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public E convertToEntityAttribute(String value) {
        return value == null ? null : Enum.valueOf(type, value.toUpperCase(Locale.ROOT));
    }
}
