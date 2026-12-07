package app.hexavore.data.food

import app.hexavore.core.database.dao.FoodDao
import app.hexavore.domain.concurrency.DispatcherProvider
import app.hexavore.domain.food.Barcode
import app.hexavore.domain.food.BarcodeLookup
import app.hexavore.domain.food.Food
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Le catalogue vu par le scanner : seule lecture qui sache que `source_ref` range des codes
 * de l'ANSES et des codes-barres, et écarte `CIQUAL`. Aucune portion relue : celle de
 * l'emballage est dans `default_serving_g`.
 */
class RoomBarcodeLookup @Inject constructor(private val dao: FoodDao, private val dispatchers: DispatcherProvider) :
    BarcodeLookup {
    override suspend fun byBarcode(code: Barcode): Food? =
        withContext(dispatchers.io) { dao.byBarcode(code.value)?.toDomain() }
}
