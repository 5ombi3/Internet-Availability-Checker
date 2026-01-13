package com.example.internetchecker.core.enums

/**
 * Тип события, для которого может быть показано уведомление пользователю.
 *
 * Используется для настройки поведения:
 * - уведомлять ли при потере нормального интернета;
 * - уведомлять ли при восстановлении;
 * - минимальный интервал между уведомлениями и т.д.
 */
enum class NotificationEventType {
    /**
     * Потеря нормального интернета:
     * переход в состояние RESTRICTED или OFFLINE из ONLINE.
     */
    INTERNET_LOST,

    /**
     * Восстановление нормального интернета:
     * переход в состояние ONLINE после RESTRICTED или OFFLINE.
     */
    INTERNET_RESTORED
}

/**
 * Удобное человекочитаемое имя для отображения в UI / логах.
 */
val NotificationEventType.label: String
    get() = when (this) {
        NotificationEventType.INTERNET_LOST -> "Потеря интернета"
        NotificationEventType.INTERNET_RESTORED -> "Восстановление интернета"
    }
