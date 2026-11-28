package com.infoguard.app.core.data.db

import androidx.room.TypeConverter
import com.infoguard.app.core.model.AccessAction
import com.infoguard.app.core.model.DocStatus
import com.infoguard.app.core.model.DocType
import com.infoguard.app.core.model.PrivacyLevel
import com.infoguard.app.core.model.ReminderType
import com.infoguard.app.core.model.Source

class Converters {

    @TypeConverter
    fun fromDocType(value: DocType?): String? = value?.name

    @TypeConverter
    fun toDocType(value: String?): DocType? = value?.let(DocType::valueOf)

    @TypeConverter
    fun fromPrivacyLevel(value: PrivacyLevel?): String? = value?.name

    @TypeConverter
    fun toPrivacyLevel(value: String?): PrivacyLevel? = value?.let(PrivacyLevel::valueOf)

    @TypeConverter
    fun fromDocStatus(value: DocStatus?): String? = value?.name

    @TypeConverter
    fun toDocStatus(value: String?): DocStatus? = value?.let(DocStatus::valueOf)

    @TypeConverter
    fun fromSource(value: Source?): String? = value?.name

    @TypeConverter
    fun toSource(value: String?): Source? = value?.let(Source::valueOf)

    @TypeConverter
    fun fromReminderType(value: ReminderType?): String? = value?.name

    @TypeConverter
    fun toReminderType(value: String?): ReminderType? = value?.let(ReminderType::valueOf)

    @TypeConverter
    fun fromAccessAction(value: AccessAction?): String? = value?.name

    @TypeConverter
    fun toAccessAction(value: String?): AccessAction? = value?.let(AccessAction::valueOf)
}
