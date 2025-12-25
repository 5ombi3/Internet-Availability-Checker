package com.example.internetchecker.core.enums

/**
 * Итоговый статус интернета по результатам проверки.
 *
 * Логика определения (совпадает с исходным Flutter-проектом):
 * 1) Белые сайты доступны + чёрные недоступны → RESTRICTED
 * 2) Белые недоступны + чёрные недоступны → OFFLINE
 * 3) Белые доступны + чёрные доступны → ONLINE
 * 4) Любой другой случай / ошибка → UNKNOWN
 */
enum class InternetStatus {
    /** ✅ Интернет доступен (белые + чёрные сайты доступны) */
    ONLINE,

    /** ❗ Интернет ограничен (белые доступны, чёрные нет) */
    RESTRICTED,

    /** ❌ Интернета нет (белые и чёрные недоступны) */
    OFFLINE,

    /** Статус ещё не определён или произошла ошибка */
    UNKNOWN
}

/**
 * Человекочитаемая подпись для отображения в UI.
 */
val InternetStatus.label: String
    get() = when (this) {
        InternetStatus.ONLINE -> "Интернет доступен"
        InternetStatus.RESTRICTED -> "Интернет ограничен"
        InternetStatus.OFFLINE -> "Интернета нет"
        InternetStatus.UNKNOWN -> "Статус неизвестен"
    }
