package com.example.labtools.data

import androidx.room.TypeConverter
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer

/**
 * Room type converters: nested values are stored as JSON text
 * ([StorageJson]). Enums need no converter; Room stores their names.
 */
class Converters {
    @TypeConverter
    fun doubleListToJson(value: List<Double>): String = StorageJson.encodeToString(StorageCodec.DOUBLE_LIST, value)

    @TypeConverter
    fun jsonToDoubleList(json: String): List<Double> = StorageJson.decodeFromString(StorageCodec.DOUBLE_LIST, json)

    @TypeConverter
    fun storedConcToJson(value: StoredConc?): String? = value?.let { StorageJson.encodeToString(StoredConc.serializer(), it) }

    @TypeConverter
    fun jsonToStoredConc(json: String?): StoredConc? = json?.let { StorageJson.decodeFromString(StoredConc.serializer(), it) }

    @TypeConverter
    fun dilutionToJson(value: AntibodyDilutionDto): String =
        StorageJson.encodeToString(AntibodyDilutionDto.serializer(), value)

    @TypeConverter
    fun jsonToDilution(json: String): AntibodyDilutionDto =
        StorageJson.decodeFromString(AntibodyDilutionDto.serializer(), json)

    @TypeConverter
    fun bufferComponentsToJson(value: List<BufferComponentDto>): String = StorageCodec.encodeBufferComponents(value)

    @TypeConverter
    fun jsonToBufferComponents(json: String): List<BufferComponentDto> =
        StorageJson.decodeFromString(StorageCodec.BUFFER_COMPONENTS, json)

    @TypeConverter
    fun assayInputToJson(value: AssayInputDto): String = StorageJson.encodeToString(AssayInputDto.serializer(), value)

    @TypeConverter
    fun jsonToAssayInput(json: String): AssayInputDto = StorageJson.decodeFromString(AssayInputDto.serializer(), json)

    @TypeConverter
    fun summaryToJson(value: AssayResultSummaryDto): String =
        StorageJson.encodeToString(AssayResultSummaryDto.serializer(), value)

    @TypeConverter
    fun jsonToSummary(json: String): AssayResultSummaryDto =
        StorageJson.decodeFromString(AssayResultSummaryDto.serializer(), json)

    @TypeConverter
    fun loadingSettingsToJson(value: LoadingSettingsDto?): String? =
        value?.let { StorageJson.encodeToString(LoadingSettingsDto.serializer(), it) }

    @TypeConverter
    fun jsonToLoadingSettings(json: String?): LoadingSettingsDto? =
        json?.let { StorageJson.decodeFromString(LoadingSettingsDto.serializer(), it) }

    @TypeConverter
    fun plateLayoutToJson(value: PlateLayoutDto): String = StorageCodec.encodePlateLayout(value)

    @TypeConverter
    fun jsonToPlateLayout(json: String): PlateLayoutDto = StorageJson.decodeFromString(PlateLayoutDto.serializer(), json)
}

/**
 * The JSON codecs behind [Converters], kept outside it so Room's processor
 * only sees plain String ↔ value methods. The seeder uses them too.
 */
internal object StorageCodec {
    val DOUBLE_LIST: KSerializer<List<Double>> = ListSerializer(Double.serializer())
    val BUFFER_COMPONENTS: KSerializer<List<BufferComponentDto>> = ListSerializer(BufferComponentDto.serializer())

    fun encodeBufferComponents(value: List<BufferComponentDto>): String =
        StorageJson.encodeToString(BUFFER_COMPONENTS, value)

    fun encodePlateLayout(value: PlateLayoutDto): String = StorageJson.encodeToString(PlateLayoutDto.serializer(), value)
}
