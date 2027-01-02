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

    /** Muestra en Bendey Resto y en [branchId] un producto que ya existía en otro lado. */
    suspend fun showProductHere(product: ElsewhereProduct, branchId: Int?): AppResult<Unit>

    /** Categorías de Bendey Resto, también las que aún no tienen productos. */
    suspend fun listCategories(withCounts: Boolean = false): AppResult<List<CategoryItem>>

    /** Si el nombre ya existe solo en Bendey, muestra esa aquí en vez de fallar ([CategoryItem.existedInErp]). */
    suspend fun createCategory(name: String, description: String = "", showInErp: Boolean = false): AppResult<CategoryItem>

    /** [showInErp] null = no tocar; [products] "show" | "hide" = también sus productos. */
    suspend fun updateCategory(
        id: Int,
        name: String,
        description: String = "",
        showInErp: Boolean? = null,
        products: String? = null,
    ): AppResult<CategoryItem>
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
