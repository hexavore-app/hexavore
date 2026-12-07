package app.hexavore.tooling.ciqual

import app.hexavore.domain.food.FoodCategory

/**
 * La nomenclature de l'ANSES vers les huit rayons. Le code fait foi, le libellé le
 * vérifie : l'import échoue si l'un dément l'autre. Le sous-groupe d'abord, le groupe en
 * repli. Ce qui n'entre dans aucun rayon reste sans rayon.
 */
internal object CiqualCategories {
    /**
     * La version de cette table, dans le nom du fichier produit : la changer fait recopier
     * la base.
     */
    const val VERSION = 1

    /**
     * Un code de l'ANSES, son intitulé attendu, et le rayon. `null` dit « regardé, sans
     * rayon ».
     */
    data class Mapping(val code: String, val expectedLabel: String, val category: FoodCategory?)

    /**
     * Les rayons et leurs sous-groupes. Les légumineuses sont des légumes, les fruits à
     * coque des snacks, les œufs sous « Viandes et poissons ».
     */
    val MAPPINGS = listOf(
        // Les groupes, en repli seulement. 01 (plats composes) et 02 (fruits, legumes,
        // legumineuses, oleagineux melanges) restent sans rayon.
        Mapping("01", "entrées et plats composés", null),
        Mapping("02", "fruits, légumes, légumineuses et oléagineux", null),
        Mapping("03", "produits céréaliers", FoodCategory.FECULENTS),
        Mapping("04", "viandes, oeufs, poissons", FoodCategory.VIANDES_POISSONS),
        Mapping("05", "produits laitiers", FoodCategory.PRODUITS_LAITIERS),
        Mapping("06", "eaux et autres boissons", FoodCategory.BOISSONS),
        Mapping("07", "produits sucrés", FoodCategory.DESSERTS),
        Mapping("08", "glaces et sorbets", FoodCategory.DESSERTS),
        Mapping("09", "matières grasses", null),
        Mapping("10", "aides culinaires et ingrédients divers", null),
        Mapping("11", "aliments infantiles", null),
        // Les 45 sous-groupes, qui font foi.
        Mapping("0101", "salades composées et crudités", null),
        Mapping("0102", "soupes", null),
        Mapping("0103", "plats composés", null),
        Mapping("0104", "pizzas, tartes et crêpes salées", null),
        Mapping("0105", "sandwichs", null),
        Mapping("0106", "feuilletées et autres entrées", null),
        // 02 -- fruits, legumes, legumineuses et oleagineux : quatre rayons pour un groupe.
        Mapping("0201", "légumes", FoodCategory.LEGUMES),
        Mapping("0202", "pommes de terre et autres tubercules", FoodCategory.FECULENTS),
        Mapping("0203", "légumineuses", FoodCategory.LEGUMES),
        Mapping("0204", "fruits", FoodCategory.FRUITS),
        Mapping("0205", "fruits à coque et graines oléagineuses", FoodCategory.SNACKS),
        // 03 -- produits cerealiers.
        Mapping("0301", "pâtes, riz et céréales", FoodCategory.FECULENTS),
        Mapping("0302", "pains et assimilés", FoodCategory.FECULENTS),
        Mapping("0303", "biscuits apéritifs", FoodCategory.SNACKS),
        Mapping("0304", "farines", FoodCategory.FECULENTS),
        Mapping("0305", "pâtes à tarte", FoodCategory.FECULENTS),
        // 04 -- viandes, oeufs, poissons.
        Mapping("0401", "viandes cuites", FoodCategory.VIANDES_POISSONS),
        Mapping("0402", "viandes crues", FoodCategory.VIANDES_POISSONS),
        Mapping("0403", "charcuteries et alternatives végétales", FoodCategory.VIANDES_POISSONS),
        Mapping("0404", "autres produits à base de viande", FoodCategory.VIANDES_POISSONS),
        Mapping("0405", "poissons cuits", FoodCategory.VIANDES_POISSONS),
        Mapping("0406", "poissons crus", FoodCategory.VIANDES_POISSONS),
        Mapping("0407", "mollusques et crustacés cuits", FoodCategory.VIANDES_POISSONS),
        Mapping("0408", "mollusques et crustacés crus", FoodCategory.VIANDES_POISSONS),
        Mapping("0409", "produits à base de poissons et produits de la mer", FoodCategory.VIANDES_POISSONS),
        Mapping("0410", "oeufs", FoodCategory.VIANDES_POISSONS),
        Mapping("0411", "alternatives végétales aux produits carnés", FoodCategory.VIANDES_POISSONS),
        // 05 -- produits laitiers.
        Mapping("0501", "laits", FoodCategory.PRODUITS_LAITIERS),
        Mapping("0502", "produits laitiers frais et alternatives végétales", FoodCategory.PRODUITS_LAITIERS),
        Mapping("0503", "fromages et alternatives végétales", FoodCategory.PRODUITS_LAITIERS),
        Mapping("0504", "crèmes et spécialités à base de crème", FoodCategory.PRODUITS_LAITIERS),
        // 06 -- eaux et autres boissons. L'eau est une boisson : la chercher est legitime.
        Mapping("0601", "eaux", FoodCategory.BOISSONS),
        Mapping("0602", "boissons sans alcool", FoodCategory.BOISSONS),
        Mapping("0603", "boisson alcoolisées", FoodCategory.BOISSONS),
        // 07 : un gateau est un dessert, une barre chocolatee un snack.
        Mapping("0701", "sucres, miels et assimilés", FoodCategory.DESSERTS),
        Mapping("0702", "chocolats et produits à base de chocolat", FoodCategory.SNACKS),
        Mapping("0703", "confiseries non chocolatées", FoodCategory.SNACKS),
        Mapping("0704", "confitures et assimilés", FoodCategory.DESSERTS),
        Mapping("0705", "viennoiseries", FoodCategory.DESSERTS),
        Mapping("0706", "biscuits sucrés", FoodCategory.SNACKS),
        Mapping("0707", "céréales de petit-déjeuner", FoodCategory.FECULENTS),
        Mapping("0708", "barres céréalières", FoodCategory.SNACKS),
        Mapping("0709", "gâteaux et pâtisseries", FoodCategory.DESSERTS),
        // 08 : des lignes sans sous-groupe retombent sur le groupe.
        Mapping("0801", "glaces", FoodCategory.DESSERTS),
        Mapping("0802", "sorbets", FoodCategory.DESSERTS),
        Mapping("0803", "desserts glacés", FoodCategory.DESSERTS),
        // 09 -- matieres grasses : aucune des huit cases. Une huile n'est pas un snack.
        Mapping("0901", "beurres", null),
        Mapping("0902", "huiles et graisses végétales", null),
        Mapping("0903", "margarines", null),
        Mapping("0904", "huiles de poissons", null),
        Mapping("0905", "autres matières grasses", null),
        // 10 -- aides culinaires et ingredients divers : un condiment ne se parcourt pas.
        Mapping("1001", "sauces", null),
        Mapping("1002", "condiments", null),
        Mapping("1003", "aides culinaires", null),
        Mapping("1004", "sels", null),
        Mapping("1005", "épices", null),
        Mapping("1006", "herbes", null),
        Mapping("1007", "algues", null),
        Mapping("1008", "denrées destinées à une alimentation particulière", null),
        Mapping("1009", "ingrédients pour végétariens", null),
        Mapping("1010", "tartinables végétariens", null),
        // 11 -- aliments infantiles : un petit pot n'est ni un legume ni un dessert.
        Mapping("1101", "laits et boissons infantiles", null),
        Mapping("1102", "petits pots salés et plats infantiles", null),
        Mapping("1103", "desserts infantiles", null),
        Mapping("1104", "céréales et biscuits infantiles", null),
    )

    private val BY_CODE = MAPPINGS.associateBy { it.code }

    /** Le rayon d'un aliment : son sous-groupe d'abord, son groupe en repli. */
    fun of(subGroupCode: String?, groupCode: String?): FoodCategory? =
        BY_CODE[subGroupCode]?.category ?: BY_CODE[groupCode]?.category

    /** Les codes que cette table connaît, pour vérifier qu'aucun n'a été oublié. */
    fun knows(code: String): Boolean = code in BY_CODE

    /** Les intitulés qui ne correspondent plus, rendus pour un seul message. */
    fun drifted(labels: Map<String, String>): List<String> =
        MAPPINGS.filter { it.code in labels && labels[it.code] != it.expectedLabel }.map {
            "  ${it.code} : attendu [${it.expectedLabel}], lu [${labels[it.code]}]"
        }
}
