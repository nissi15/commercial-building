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
    @Query("SELECT * FROM rent_changes") fun rentChanges(): Flow<List<RentChangeEntity>>
    @Query("SELECT * FROM payments") fun payments(): Flow<List<PaymentEntity>>
    @Query("SELECT * FROM expenses") fun expenses(): Flow<List<ExpenseEntity>>
    @Query("SELECT * FROM repairs") fun repairs(): Flow<List<RepairEntity>>
    @Query("SELECT * FROM closed_months") fun closedMonths(): Flow<List<ClosedMonthEntity>>
    @Query("SELECT * FROM audit_log ORDER BY id DESC") fun audit(): Flow<List<AuditEntity>>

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

    @Insert suspend fun insertPayment(p: PaymentEntity): Long
    @Update suspend fun updatePayment(p: PaymentEntity)
}

@Database(
    entities = [
        RoomEntity::class, TenantEntity::class, AgreementEntity::class, AgreementRoomEntity::class,
        RentChangeEntity::class, PaymentEntity::class, ExpenseEntity::class, RepairEntity::class,
        AuditEntity::class, ClosedMonthEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class DhDatabase : RoomDatabase() {
    abstract fun dao(): DhDao

    companion object {
        fun open(context: Context): DhDatabase =
            Room.databaseBuilder(context, DhDatabase::class.java, "diamond-house.db").build()
    }
}
