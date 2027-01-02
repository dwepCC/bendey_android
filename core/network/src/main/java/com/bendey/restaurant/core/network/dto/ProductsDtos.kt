package com.bendey.restaurant.core.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive

@Serializable
data class ProductDto(
    val id: Int,
    val code: String = "",
    val name: String,
    val description: String? = null,
    @SerialName("sale_price") val salePrice: Double = 0.0,
    @SerialName("purchase_price") val purchasePrice: Double? = null,
    val unit: String = "NIU",
    @SerialName("category_id") val categoryId: Int? = null,
    @SerialName("category_name") val categoryName: String? = null,
    @SerialName("preparation_area_id") val preparationAreaId: Int? = null,
    @SerialName("preparation_area") val preparationArea: PreparationAreaDto? = null,
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("is_restaurant") val isRestaurant: Boolean = true,
    @SerialName("has_modifiers") val hasModifiers: Boolean = false,
    @SerialName("has_variants") val hasVariants: Boolean = false,
    @SerialName("manage_stock") val manageStock: Boolean = false,
    @SerialName("min_stock") val minStock: Double = 0.0,
    @SerialName("stock_by_presentation") val stockByPresentation: Boolean = false,
    @SerialName("stock_total") val stockTotal: Double? = null,
    @SerialName("stock_by_branch") val stockByBranch: List<ProductReportBranchStockDto>? = null,
    val active: Boolean = true,
    @SerialName("available_for_sale") val availableForSale: Boolean = true,
    @SerialName("igv_affectation_type") val igvAffectationType: String? = null,
    @SerialName("price_includes_igv") val priceIncludesIgv: Boolean? = null,
    @SerialName("product_type") val productType: String? = null,
    /** Se ve en Bendey. null = el servidor aún no lo informa. */
    @SerialName("show_in_erp") val showInErp: Boolean? = null,
)

/** Categoría que pasó a verse en una aplicación porque se mostró un producto suyo. */
@Serializable
data class CategoryShownDto(
    val id: Int = 0,
    val name: String = "",
    val app: String = "",
)

/** Producto o categoría que ya existe pero no se ve aquí. */
@Serializable
data class ExistingRecordDto(
    val id: Int,
    val name: String = "",
    val description: String? = null,
    @SerialName("show_in_erp") val showInErp: Boolean? = null,
    @SerialName("show_in_resto") val showInResto: Boolean? = null,
    @SerialName("branch_ids") val branchIds: List<Int>? = null,
)

@Serializable
data class BulkVisibilityRequestDto(
    val ids: List<Int>,
    @SerialName("show_in_erp") val showInErp: Boolean? = null,
    @SerialName("show_in_resto") val showInResto: Boolean? = null,
)

@Serializable
data class BulkBranchesRequestDto(
    val ids: List<Int>,
    val add: List<Int>? = null,
    val remove: List<Int>? = null,
)

@Serializable
data class BulkPlacesFailureDto(
    val id: Int = 0,
    val error: String = "",
)

@Serializable
data class BulkPlacesResponseDto(
    val updated: Int = 0,
    val failed: List<BulkPlacesFailureDto>? = null,
)

@Serializable
data class ProductListResponseDto(
    val data: List<ProductDto> = emptyList(),
    val total: Int? = null,
)

@Serializable
data class CategoryDto(
    val id: Int,
    val name: String,
    val description: String? = null,
    @SerialName("parent_id") val parentId: Int? = null,
    val active: Boolean? = null,
    @SerialName("show_in_erp") val showInErp: Boolean? = null,
    @SerialName("show_in_resto") val showInResto: Boolean? = null,
    /** Solo con counts=1. */
    @SerialName("products_erp") val productsErp: Int? = null,
    @SerialName("products_total") val productsTotal: Int? = null,
)

@Serializable
data class ProductDataResponseDto(
    val data: ProductDto,
    @SerialName("categories_shown") val categoriesShown: List<CategoryShownDto>? = null,
)

@Serializable
data class ProductUpdateResponseDto(
    @SerialName("categories_shown") val categoriesShown: List<CategoryShownDto>? = null,
)

@Serializable
data class ProductDetailResponseDto(
    val data: ProductDto,
    @SerialName("modifier_group_ids") val modifierGroupIds: List<Int> = emptyList(),
    val presentations: List<ProductPresentationDto> = emptyList(),
    /** Sucursales donde está. null = el servidor aún no lo informa. */
    @SerialName("branch_ids") val branchIds: List<Int>? = null,
)

@Serializable
data class CategoryDataResponseDto(
    val data: CategoryDto,
)

@Serializable
data class CreateProductRequestDto(
    val name: String,
    val code: String = "",
    val description: String = "",
    @SerialName("image_url") val imageUrl: String = "",
    val unit: String = "NIU",
    @SerialName("sale_price") val salePrice: Double,
    @SerialName("purchase_price") val purchasePrice: Double = 0.0,
    @SerialName("category_id") val categoryId: Int? = null,
    @SerialName("preparation_area_id") val preparationAreaId: Int? = null,
    // Vacio = «sin declarar»: el backend aplica la politica del tenant al crear.
    @SerialName("igv_affectation_type") val igvAffectationType: String = "",
    @SerialName("price_includes_igv") val priceIncludesIgv: Boolean = true,
    @SerialName("manage_stock") val manageStock: Boolean = false,
    @SerialName("min_stock") val minStock: Double = 0.0,
    @SerialName("stock_by_presentation") val stockByPresentation: Boolean = false,
    @SerialName("initial_stock") val initialStock: Double? = null,
    @SerialName("has_modifiers") val hasModifiers: Boolean = false,
    @SerialName("has_variants") val hasVariants: Boolean = false,
    @SerialName("is_restaurant") val isRestaurant: Boolean = true,
    @SerialName("modifier_group_ids") val modifierGroupIds: List<Int> = emptyList(),
    val presentations: List<ProductPresentationDto> = emptyList(),
    @SerialName("available_for_sale") val availableForSale: Boolean = true,
    @SerialName("product_type") val productType: String = "comercial",
    @SerialName("show_in_erp") val showInErp: Boolean? = null,
    // null = la sucursal activa.
    @SerialName("branch_ids") val branchIds: List<Int>? = null,
)

/** Id elegido, o el null explícito que le dice al servidor que se quitó. */
fun idOrCleared(id: Int?): JsonElement = id?.let { JsonPrimitive(it) } ?: JsonNull

@Serializable
data class ProductRefDto(val id: Int = 0, val name: String = "")

@Serializable
data class ProductDeleteCheckDto(
    @SerialName("blocking_combos") val blockingCombos: List<ProductRefDto>? = null,
    @SerialName("blocking_recipes") val blockingRecipes: List<ProductRefDto>? = null,
)

@Serializable
data class UpdateProductRequestDto(
    val name: String? = null,
    val code: String? = null,
    val description: String? = null,
    val unit: String? = null,
    @SerialName("sale_price") val salePrice: Double? = null,
    @SerialName("purchase_price") val purchasePrice: Double? = null,
    // Ver [idOrCleared]: null = no tocar, JsonNull = quitar.
    @SerialName("category_id") val categoryId: JsonElement? = null,
    @SerialName("preparation_area_id") val preparationAreaId: JsonElement? = null,
    @SerialName("igv_affectation_type") val igvAffectationType: String? = null,
    @SerialName("price_includes_igv") val priceIncludesIgv: Boolean? = null,
    @SerialName("manage_stock") val manageStock: Boolean? = null,
    @SerialName("min_stock") val minStock: Double? = null,
    // null = no tocar el campo en el servidor. Importa: Android no siempre conoce
    // este flag y no debe apagarlo al guardar desde su ficha.
    @SerialName("stock_by_presentation") val stockByPresentation: Boolean? = null,
    @SerialName("available_for_sale") val availableForSale: Boolean? = null,
    @SerialName("is_restaurant") val isRestaurant: Boolean? = null,
    @SerialName("has_modifiers") val hasModifiers: Boolean? = null,
    @SerialName("has_variants") val hasVariants: Boolean? = null,
    @SerialName("modifier_group_ids") val modifierGroupIds: List<Int>? = null,
    val presentations: List<ProductPresentationDto>? = null,
    @SerialName("product_type") val productType: String? = null,
    // null = no tocar.
    @SerialName("show_in_erp") val showInErp: Boolean? = null,
    @SerialName("branch_ids") val branchIds: List<Int>? = null,
)

@Serializable
data class CategoryUpsertRequestDto(
    val name: String,
    val description: String = "",
    @SerialName("show_in_erp") val showInErp: Boolean? = null,
    @SerialName("show_in_resto") val showInResto: Boolean? = null,
    /** "show" | "hide": también sus productos. null = solo la categoría. */
    val products: String? = null,
)

@Serializable
data class StockSummaryResponseDto(
    val data: Map<String, Double> = emptyMap(),
)

@Serializable
data class ProductReportBranchStockDto(
    @SerialName("branch_id") val branchId: Int = 0,
    @SerialName("branch_name") val branchName: String = "",
    val quantity: Double = 0.0,
)

@Serializable
data class ProductReportDto(
    val id: Int,
    val code: String = "",
    val name: String,
    val unit: String = "NIU",
    @SerialName("sale_price") val salePrice: Double = 0.0,
    @SerialName("purchase_price") val purchasePrice: Double? = null,
    @SerialName("category_name") val categoryName: String? = null,
    @SerialName("manage_stock") val manageStock: Boolean = false,
    @SerialName("min_stock") val minStock: Double = 0.0,
    @SerialName("stock_total") val stockTotal: Double = 0.0,
    @SerialName("stock_by_branch") val stockByBranch: List<ProductReportBranchStockDto> = emptyList(),
    val active: Boolean = true,
)

/** GET /api/products/{id}/combos: combos vigentes que llevan el producto. */
@Serializable
data class ComboRefDto(
    val id: Int = 0,
    val name: String = "",
)
