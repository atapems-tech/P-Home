package com.example.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.ServiceOfferEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ServiceOfferDao {

    @Query("SELECT * FROM service_offers ORDER BY isFeaturedByManager DESC, isActive DESC, discountPercent DESC, createdTimestamp DESC")
    fun getAllServiceOffersFlow(): Flow<List<ServiceOfferEntity>>

    @Query("SELECT * FROM service_offers ORDER BY createdTimestamp DESC")
    suspend fun getAllServiceOffers(): List<ServiceOfferEntity>

    @Query("SELECT * FROM service_offers WHERE technicianId = :techId ORDER BY isActive DESC, createdTimestamp DESC")
    fun getServiceOffersByTechnicianFlow(techId: String): Flow<List<ServiceOfferEntity>>

    @Query("SELECT * FROM service_offers WHERE id = :offerId LIMIT 1")
    suspend fun getServiceOfferById(offerId: String): ServiceOfferEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertServiceOffer(offer: ServiceOfferEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertServiceOffers(offers: List<ServiceOfferEntity>)

    @Query("UPDATE service_offers SET isActive = :isActive, updatedAt = :updatedAt WHERE id = :offerId")
    suspend fun setServiceOfferActive(
        offerId: String,
        isActive: Boolean,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("DELETE FROM service_offers WHERE id = :offerId")
    suspend fun deleteServiceOffer(offerId: String)
}
