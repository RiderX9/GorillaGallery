package com.gorilla.gallery.data.repo

import com.gorilla.gallery.data.db.AppDatabase

class ImageLabelRepository(database: AppDatabase) {
    private val dao = database.imageLabelDao()

    suspend fun getTags(imagePath: String): List<String> = dao.getTags(imagePath)

    suspend fun searchImagePaths(query: String): Set<String> {
        val clean = query.trim()
        if (clean.isBlank()) return emptySet()

        val textTerms = buildSet {
            add(clean.lowercase())
            singularize(clean.lowercase())?.let(::add)
        }
        return textTerms.flatMap { term -> dao.searchByTag(term) }.map { it.imagePath }.toSet()
    }

    private fun singularize(term: String): String? =
        when {
            term.length > 3 && term.endsWith("ies") -> term.dropLast(3) + "y"
            term.length > 3 && term.endsWith("ses") -> term.dropLast(2)
            term.length > 3 && term.endsWith("s") && !term.endsWith("ss") -> term.dropLast(1)
            else -> null
        }
}
