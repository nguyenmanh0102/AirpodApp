package com.vmtt.podsfake.database

import androidx.room3.AutoMigration
import androidx.room3.DeleteColumn
import androidx.room3.migration.AutoMigrationSpec
import androidx.room3.ColumnTypeConverters
import androidx.room3.Database
import androidx.room3.RoomDatabase
import com.vmtt.podsfake.database.app.AppSettingsDao
import com.vmtt.podsfake.database.app.AppSettingsEntity
import com.vmtt.podsfake.database.app.AppStateDao
import com.vmtt.podsfake.database.app.AppStateEntity
import com.vmtt.podsfake.database.apple.AppleDao
import com.vmtt.podsfake.database.apple.AppleEntity
import com.vmtt.podsfake.database.heartrate.HeartRateDao
import com.vmtt.podsfake.database.heartrate.HeartRateSampleEntity
import com.vmtt.podsfake.database.widget.WidgetConfigDao
import com.vmtt.podsfake.database.widget.WidgetConfigEntity

@ColumnTypeConverters(Converters::class)
@Database(
    entities = [
        AppleEntity::class,
        AppSettingsEntity::class,
        AppStateEntity::class,
        WidgetConfigEntity::class,
        HeartRateSampleEntity::class
    ],
    version = 4,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4, spec = PodsDatabase.AutoMigration3To4::class),
    ]
)
abstract class PodsDatabase: RoomDatabase() {

    // Bản Pods duy nhất không còn cột trạng thái của các bản phân phối cũ
    // và không còn cột premium: mọi tính năng hoạt động trực tiếp.
    @DeleteColumn.Entries(
        DeleteColumn(tableName = "AppStateEntity", columnName = "reviewPrompted"),
        DeleteColumn(tableName = "AppStateEntity", columnName = "timeUntilFOSSPremiumExpiry"),
        DeleteColumn(tableName = "AppStateEntity", columnName = "isPremium")
    )
    class AutoMigration3To4 : AutoMigrationSpec

    abstract fun appleDao(): AppleDao

    abstract fun appSettingsDao(): AppSettingsDao
    abstract fun appStateDao(): AppStateDao

    abstract fun widgetConfigDao(): WidgetConfigDao

    abstract fun heartRateDao(): HeartRateDao
}
