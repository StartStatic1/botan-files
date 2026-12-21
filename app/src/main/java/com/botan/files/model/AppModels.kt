package com.botan.files.model

enum class AppTab(val label: String) {
    HOME("Início"),
    FILES("Arquivos"),
    TRASH("Lixeira")
}

enum class SortOption(val label: String) {
    NAME_ASC("Nome (A–Z)"),
    NAME_DESC("Nome (Z–A)"),
    DATE_DESC("Mais recentes"),
    DATE_ASC("Mais antigas"),
    SIZE_DESC("Maior tamanho"),
    SIZE_ASC("Menor tamanho"),
    COUNT_DESC("Mais itens"),
    COUNT_ASC("Menos itens")
}

enum class ViewMode {
    LIST,
    GRID
}

enum class AppThemeMode(val id: String, val label: String) {
    DARK("dark", "Escuro"),
    LIGHT("light", "Claro"),
    SYSTEM("system", "Sistema"),
    BOTAN("botan", "Botan");

    companion object {
        fun fromId(id: String?): AppThemeMode =
            entries.firstOrNull { it.id == id } ?: DARK
    }
}

enum class ListStyle(val id: String, val label: String) {
    MODERN("modern", "Moderno"),
    CLASSIC_PC("classic_pc", "Clássico (PC)");

    companion object {
        fun fromId(id: String?): ListStyle =
            entries.firstOrNull { it.id == id } ?: MODERN
    }
}

enum class TrashAutoClean(val days: Int, val label: String) {
    OFF(0, "Desativada"),
    DAYS_7(7, "7 dias"),
    DAYS_30(30, "30 dias");

    companion object {
        fun fromDays(days: Int): TrashAutoClean =
            entries.firstOrNull { it.days == days } ?: OFF
    }
}

data class ClipboardState(
    val items: List<FileItem>,
    val isMove: Boolean
)

data class AppSettings(
    val instantDelete: Boolean = true,
    val directDelete: Boolean = false,
    val showHidden: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val listStyle: ListStyle = ListStyle.MODERN,
    val confirmBeforeTrash: Boolean = false,
    val trashAutoClean: TrashAutoClean = TrashAutoClean.OFF,
    val autoCheckUpdates: Boolean = true
)
