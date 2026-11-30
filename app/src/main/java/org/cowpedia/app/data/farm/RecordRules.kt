package org.cowpedia.app.data.farm


object RecordRules {
    const val animalLimit = 80
    const val noteLimit = 1000

    fun valid(animal: String, note: String) =
        animal.isNotBlank() && note.isNotBlank() && animal.length <= animalLimit && note.length <= noteLimit
}
