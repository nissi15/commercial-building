package rw.diamondhouse.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.YearMonth

class Converters {
    @TypeConverter fun dateToText(d: LocalDate?): String? = d?.toString()
    @TypeConverter fun textToDate(s: String?): LocalDate? = s?.let(LocalDate::parse)
    @TypeConverter fun monthToText(m: YearMonth?): String? = m?.toString()
    @TypeConverter fun textToMonth(s: String?): YearMonth? = s?.let(YearMonth::parse)
}

@Dao
interface DhDao {
    @Query("SELECT * FROM rooms ORDER BY code") fun rooms(): Flow<List<RoomEntity>>
    @Query("SELECT * FROM tenants") fun tenants(): Flow<List<TenantEntity>>
    @Query("SELECT * FROM agreements") fun agreements(): Flow<List<AgreementEntity>>
    @Query("SELECT * FROM agreement_rooms") fun agreementRooms(): Flow<List<AgreementRoomEntity>>
    @Query("SELECT * FROM rent_changes ORDER BY id") fun rentChanges(): Flow<List<RentChangeEntity>>
    @Query("SELECT * FROM payments") fun payments(): Flow<List<PaymentEntity>>
    @Query("SELECT * FROM expenses") fun expenses(): Flow<List<ExpenseEntity>>
    @Query("SELECT * FROM repairs") fun repairs(): Flow<List<RepairEntity>>
    @Query("SELECT * FROM closed_months") fun closedMonths(): Flow<List<ClosedMonthEntity>>
    @Query("SELECT * FROM audit_log ORDER BY id DESC") fun audit(): Flow<List<AuditEntity>>
    @Query("SELECT * FROM documents ORDER BY id DESC") fun documents(): Flow<List<DocumentEntity>>

    @Query("SELECT COUNT(*) FROM tenants") suspend fun tenantCount(): Int
    @Query("SELECT * FROM payments WHERE id = :id") suspend fun payment(id: Long): PaymentEntity?
    @Query("SELECT * FROM tenants WHERE id = :id") suspend fun tenant(id: Long): TenantEntity?
    @Query("SELECT COUNT(*) FROM closed_months WHERE month = :month") suspend fun isClosed(month: YearMonth): Int

    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertRooms(items: List<RoomEntity>)
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertTenants(items: List<TenantEntity>)
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertAgreements(items: List<AgreementEntity>)
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertAgreementRooms(items: List<AgreementRoomEntity>)
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertRentChanges(items: List<RentChangeEntity>)
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertPayments(items: List<PaymentEntity>)
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertExpenses(items: List<ExpenseEntity>)
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertRepairs(items: List<RepairEntity>)
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertClosedMonths(items: List<ClosedMonthEntity>)
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertAudit(items: List<AuditEntity>)

    @Query("SELECT * FROM agreements WHERE tenantId = :tenantId ORDER BY start DESC, id DESC LIMIT 1") suspend fun agreementOf(tenantId: Long): AgreementEntity?
    @Query("SELECT roomCode FROM agreement_rooms WHERE agreementId = :agreementId") suspend fun roomsOf(agreementId: Long): List<String>
    @Query("DELETE FROM agreement_rooms WHERE agreementId = :agreementId") suspend fun clearRoomsOf(agreementId: Long)
    @Query("SELECT code FROM rooms") suspend fun roomCodes(): List<String>
    @Query("SELECT COUNT(*) FROM agreement_rooms WHERE roomCode = :code") suspend fun roomUses(code: String): Int
    @Query("DELETE FROM rooms WHERE code = :code") suspend fun deleteRoom(code: String)
    @Query("SELECT MAX(month) FROM closed_months") suspend fun lastClosed(): YearMonth?
    @Query("SELECT * FROM rent_changes WHERE id = :id") suspend fun rentChange(id: Long): RentChangeEntity?
    @Query("DELETE FROM rent_changes WHERE id = :id") suspend fun deleteRentChange(id: Long)

    /** The tenant who has a room on or after a day, other than [except]. */
    @Query(
        "SELECT t.name FROM agreement_rooms ar JOIN agreements a ON a.id = ar.agreementId JOIN tenants t ON t.id = a.tenantId " +
            "WHERE ar.roomCode = :code AND t.archived = 0 AND t.id != :except AND (a.endedOn IS NULL OR a.endedOn >= :from) LIMIT 1",
    )
    suspend fun roomTakenBy(code: String, except: Long, from: LocalDate): String?

    @Insert suspend fun insertTenant(t: TenantEntity): Long
    @Update suspend fun updateTenant(t: TenantEntity)
    @Insert suspend fun insertAgreement(a: AgreementEntity): Long
    @Update suspend fun updateAgreement(a: AgreementEntity)
    @Insert suspend fun insertPayment(p: PaymentEntity): Long
    @Update suspend fun updatePayment(p: PaymentEntity)

    @Query("SELECT * FROM expenses WHERE id = :id") suspend fun expense(id: Long): ExpenseEntity?
    @Query("SELECT COUNT(*) FROM expenses WHERE repairId = :repairId") suspend fun costsOf(repairId: Long): Int
    @Update suspend fun updateExpense(e: ExpenseEntity)
    @Query("DELETE FROM expenses WHERE id = :id") suspend fun deleteExpense(id: Long)
    @Query("SELECT * FROM repairs WHERE id = :id") suspend fun repair(id: Long): RepairEntity?
    @Update suspend fun updateRepair(r: RepairEntity)
    @Insert suspend fun insertDocument(d: DocumentEntity)
    @Query("SELECT * FROM documents WHERE id = :id") suspend fun document(id: Long): DocumentEntity?
    @Query("DELETE FROM documents WHERE id = :id") suspend fun deleteDocument(id: Long)
}

@Database(
    entities = [
        RoomEntity::class, TenantEntity::class, AgreementEntity::class, AgreementRoomEntity::class,
        RentChangeEntity::class, PaymentEntity::class, ExpenseEntity::class, RepairEntity::class,
        AuditEntity::class, ClosedMonthEntity::class, DocumentEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class DhDatabase : RoomDatabase() {
    abstract fun dao(): DhDao

    companion object {
        fun open(context: Context): DhDatabase =
            Room.databaseBuilder(context, DhDatabase::class.java, "diamond-house.db").addMigrations(addTaxNumberAndSecondPhone, addDocuments).build()

        private val addTaxNumberAndSecondPhone = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tenants ADD COLUMN tin TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE tenants ADD COLUMN otherPhone TEXT NOT NULL DEFAULT ''")
            }
        }

        private val addDocuments = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE expenses ADD COLUMN reference TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE repairs ADD COLUMN completedOn TEXT")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `documents` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `kind` TEXT NOT NULL, " +
                        "`tenantId` INTEGER, `addedOn` TEXT NOT NULL, `file` TEXT NOT NULL, `type` TEXT NOT NULL)",
                )
            }
        }
    }
}
