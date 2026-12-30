package nl.giejay.mediaslider.model

import android.content.Context
import com.zeuskartik.mediaslider.R
import kotlinx.serialization.Serializable

private const val DEFAULT_FONT_SIZE = 18
private const val CLOCK_FONT_SIZE = 48

@Serializable
enum class MetaDataType(val titleResId: Int, val defaultFontSize: Int = DEFAULT_FONT_SIZE) {
    ALBUM_NAME(R.string.album_name),
    CAMERA(R.string.camera),
    CAMERA_SETTINGS(R.string.camera_settings),
    LENS(R.string.lens),
    FOCAL_LENGTH(R.string.focal_length),
    APERTURE(R.string.aperture),
    SHUTTER_SPEED(R.string.shutter_speed),
    ISO(R.string.iso),
    CITY(R.string.city),
    CLOCK(R.string.clock, CLOCK_FONT_SIZE),
    COUNTRY(R.string.country),
    DATE(R.string.date),
    DATE_TIME(R.string.date_time_taken),
    DESCRIPTION(R.string.description),
    FILENAME(R.string.filename),
    FILEPATH(R.string.filepath),
    MEDIA_COUNT(R.string.media_count),
    PEOPLE(R.string.people),
    TIME(R.string.time_taken),
    CURRENT_DATE(R.string.current_date),

    /** Empty space between two fields instead of data. The only type a layout can hold more than once. */
    SPACER(R.string.spacer),
    ;

    fun getTitle(context: Context): String = context.getString(titleResId)
}
