package com.bendey.restaurant.core.domain.products

import com.bendey.restaurant.core.domain.model.AppResult

interface ProductsRepository {
    suspend fun listProducts(query: ProductListQuery): AppResult<Pair<List<ProductItem>, Int>>
    suspend fun getProduct(id: Int): AppResult<ProductItem>
    suspend fun getProductDetail(id: Int): AppResult<ProductDetail>
    suspend fun createProduct(input: ProductFormInput): AppResult<ProductItem>
    suspend fun updateProduct(id: Int, input: ProductFormInput): AppResult<ProductItem>
    /** Qué combos y recetas lo usan; consultar antes de eliminar. */
    suspend fun checkDeleteProduct(id: Int): AppResult<ProductDeleteCheck>
    suspend fun deleteProduct(id: Int): AppResult<Unit>
    /** Activa/desactiva un producto sin eliminarlo. */
    suspend fun toggleProduct(id: Int): AppResult<Unit>

    /** Combos vigentes que llevan el producto (fijo o a elegir). */
    suspend fun combosUsingProduct(id: Int): AppResult<List<ComboRef>>

    suspend fun listCategories(): AppResult<List<CategoryItem>>
    suspend fun createCategory(name: String, description: String = ""): AppResult<CategoryItem>
    suspend fun updateCategory(id: Int, name: String, description: String = ""): AppResult<CategoryItem>
    suspend fun deleteCategory(id: Int): AppResult<Unit>
    suspend fun searchForComboEditor(query: String, page: Int = 1): AppResult<Pair<List<ProductItem>, Int>>
    suspend fun getStockSummary(productIds: List<Int>): AppResult<Map<Int, Double>>

    suspend fun listProductReport(query: ProductReportQuery): AppResult<Pair<List<ProductReportItem>, Int>>

    /** Resuelve nombres por ID usando hints locales, caché en memoria y GET /products/{id} en paralelo. */
    suspend fun resolveProductNames(
        productIds: Collection<Int>,
        knownNames: Map<Int, String> = emptyMap(),
    ): AppResult<Map<Int, String>>

    /** Detalle de varios productos en paralelo (modificadores / presentaciones de combo). */
    suspend fun getProductDetails(productIds: Collection<Int>): AppResult<Map<Int, ProductDetail>>
}
