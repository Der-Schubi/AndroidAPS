package app.aaps.database.persistence.converters

import app.aaps.core.data.model.FD
import app.aaps.database.entities.Food
import kotlin.math.roundToInt

// Local bridge: the database is at version 37 (food values are REAL, with barcode, image, note
// and fiber columns), but FD still has whole numbers and no new fields. Values are rounded when
// they are read. The new columns are not used and are written as null.
// Remove this bridge when the full food change (PR 5901) is taken.

fun Food.fromDb(): FD =
    FD(
        id = this.id,
        version = this.version,
        dateCreated = this.dateCreated,
        isValid = this.isValid,
        referenceId = this.referenceId,
        name = this.name,
        category = this.category,
        subCategory = this.subCategory,
        portion = this.portion,
        carbs = this.carbs.roundToInt(),
        fat = this.fat?.roundToInt(),
        protein = this.protein?.roundToInt(),
        energy = this.energy?.roundToInt(),
        unit = this.unit,
        gi = this.gi,
        ids = this.interfaceIDs.fromDb()
    )

fun FD.toDb(): Food =
    Food(
        id = this.id,
        version = this.version,
        dateCreated = this.dateCreated,
        isValid = this.isValid,
        referenceId = this.referenceId,
        name = this.name,
        category = this.category,
        subCategory = this.subCategory,
        portion = this.portion,
        carbs = this.carbs.toDouble(),
        fat = this.fat?.toDouble(),
        protein = this.protein?.toDouble(),
        energy = this.energy?.toDouble(),
        unit = this.unit,
        gi = this.gi,
        interfaceIDs_backing = this.ids.toDb()
    )
