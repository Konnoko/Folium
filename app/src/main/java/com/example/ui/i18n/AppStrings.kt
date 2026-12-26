package com.example.ui.i18n

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import com.example.data.model.AppLanguage
import com.example.data.model.ReadingTheme
import com.example.data.model.TranslatorPreference

/**
 * Interface-backed localization bundle so Folium never hits the JVM/DEX 255-argument
 * constructor/copy method signature limit as strings grow.
 */
@Immutable
interface FolioStrings {
    val language: AppLanguage
    // Library
    val libraryTitle: String
    val importDocument: String
    val search: String
    val searchPlaceholder: String
    val filterAll: String
    val filterBooks: String
    val filterPdf: String
    val filterEpub: String
    val filterCbz: String
    val filterFavorites: String
    val filterAnnotated: String
    val moreActions: String
    val moveToBooks: String
    val moveToManga: String
    val movedToBooks: (String) -> String
    val movedToManga: (String) -> String
    val addToFavorites: String
    val removeFromFavorites: String
    val viewGrid: String
    val viewList: String
    val settings: String
    val emptyLibraryTitle: String
    val emptyLibraryBody: String
    val noMatchesTitle: String
    val noMatchesBody: String
    val deleteDocumentTitle: String
    val deleteDocumentBody: (String) -> String
    val delete: String
    val close: String
    val cancel: String
    val save: String
    val back: String
    val loading: String
    val documentDeleted: String
    val pageShort: (Int, Int) -> String
    val chapterShort: (Int, Int) -> String
    val pageLabel: (Int) -> String
    val chapterLabel: (Int) -> String
    // Settings & Translator
    val settingsTitle: String
    val languageLabel: String
    val languageEs: String
    val languageEn: String
    val pdfDarkFilterTitle: String
    val pdfDarkFilterSubtitle: String
    val gesturesSectionTitle: String
    val tapCornersTitle: String
    val tapCornersSubtitle: String
    val showTapZonesHint: String
    val tapZonesGuideResetHint: String
    val foliumFolderSectionTitle: String
    val foliumFolderAutoScanTitle: String
    val foliumFolderAutoScanSubtitle: String
    val foliumFolderPathLabel: (String) -> String
    val foliumFolderLinkButton: String
    val foliumFolderLinkedStatus: String
    val foliumFolderScanNow: String
    val foliumFolderCreatedMsg: (String) -> String
    val foliumFolderNewFoundMsg: (Int) -> String
    val foliumFolderNoNewMsg: String
    val translatorTitle: String
    val translatorSubtitle: String
    val translatorDefaultLabel: String
    val installedStatus: String
    val notDetectedStatus: String
    val notInstalledApps: String
    val translatorNotInstalledTitle: (String) -> String
    val translatorNotInstalledBody: (String, String) -> String
    val useOtherApp: (String) -> String
    val openWebTranslator: (String) -> String
    val chooseAnotherApp: String
    val playStore: String
    val prefAskLabel: String
    val prefAskDesc: String
    val prefDeepLLabel: String
    val prefDeepLDesc: String
    val prefGoogleLabel: String
    val prefGoogleDesc: String
    val googleTranslateName: String
    // Reader
    val readingSettingsTitle: String
    val fontSizeLabel: String
    val lineSpacingLabel: String
    val spacingCompact: String
    val spacingMedium: String
    val spacingWide: String
    val readerHint: String
    val pdfTextHint: String
    val selectTextPill: String
    val pdfNoTextBody: String
    val backToPageMode: String
    val tocTitle: String
    val goToPageTitle: String
    val prevPage: String
    val nextPage: String
    val tapZonesGuideTitle: String
    val tapZonesGuideSubtitle: String
    val tapZoneBothLabel: String
    val tapZoneSeparateLabel: String
    val tapZonePrevLabel: String
    val tapZoneNextLabel: String
    val tapZoneHeightLabel: (Int) -> String
    val tapZoneWidthLabel: (Int) -> String
    val tapZoneTransparencyLabel: (Int) -> String
    val tapZoneResetLabel: String
    val tapZonesGuideDismiss: String
    val noNotesTitle: String
    val noNotesBody: String
    val wordPill: String
    val sentencePill: String
    val selectionStartLabel: String
    val selectionEndLabel: String
    val expandStartDesc: String
    val shrinkStartDesc: String
    val shrinkEndDesc: String
    val expandEndDesc: String
    val selectionWordCount: (Int) -> String
    val selectionGuideTitle: String
    val selectionGuideSubtitle: String
    val selectionGuideStartPlus: String
    val selectionGuideStartMinus: String
    val selectionGuideEndMinus: String
    val selectionGuideEndPlus: String
    val selectionGuideDisabledNote: String
    val selectionGuideDontRemind: String
    val selectionGuideGotIt: String
    val annotate: String
    val copy: String
    val copiedToClipboard: String
    val closeSelection: String
    val translateWithDeepL: String
    val annotationsTitle: (Int) -> String
    val addPageNote: String
    val exportAnnotations: String
    val emptyAnnotationsBody: String
    val newAnnotationTitle: String
    val editAnnotationTitle: String
    val quoteInputLabel: String
    val noteInputLabel: String
    val noteInputPlaceholder: String
    val highlightToneLabel: String
    val highlight: String
    val highlightedSavedMsg: String
    val customColorLabel: String
    val customColorPickerTitle: String
    val applyColor: String
    val hueLabel: String
    val saturationLabel: String
    val brightnessLabel: String
    val translateSaveTipTitle: String
    val translateSaveTipBody: String
    val translateSaveTipGuideHint: String
    val translateSaveTipConfirm: String
    val detectedTranslationTitle: String
    val saveTranslationAction: String
    val editAction: String
    val pasteTranslationAction: String
    val translationSavedMsg: String
    val savedNotePopupTitle: String
    val annotationDeleted: String
    // First-launch onboarding guide & Folium folder setup
    val onboardingTitle: String
    val onboardingSubtitle: String
    val onboardingTipLibraryTitle: String
    val onboardingTipLibraryBody: String
    val onboardingTipReaderTitle: String
    val onboardingTipReaderBody: String
    val onboardingTipGesturesTitle: String
    val onboardingTipGesturesBody: String
    val onboardingTipAutoHideTitle: String
    val onboardingTipAutoHideBody: String
    val onboardingFolderTitle: String
    val onboardingFolderBody: String
    val onboardingCreateFolderButton: String
    val onboardingLoadFolderButton: String
    val onboardingFolderReadyLabel: (String) -> String
    val onboardingContinueButton: String
    val onboardingSkipButton: String
    val themeLabel: String
    val themeLight: String
    val themeDark: String
    val themeAuto: String
    val readingThemeWhite: String
    val readingThemeBlack: String
    val readingThemeAmoled: String
    val addBookToFavorites: String
    val bookInFavorites: String
    // Cloud image translation
    val ocrActionLabel: String
    val ocrReaderButtonTitle: String
    val ocrReaderButtonSubtitle: String
    val ocrTranslateImageLabel: String
    val cloudTranslateSheetTitle: String
    val cloudTranslateSheetSubtitle: String
    val cloudTranslateStageCropping: String
    val cloudTranslateStageSending: String
    val cloudTranslateStageTranslating: String
    val cloudTranslateResultLabel: String
    val cloudTranslateNoTextTitle: String
    val cloudTranslateNoTextBody: String
    val cloudTranslateErrorTitle: String
    val cloudTranslateTimeoutError: String
    val cloudTranslateGenericError: String
    val cloudTranslateRetry: String
    val cloudTranslateCustomKeySubtitle: String
    val cloudTranslateFavoriteButton: String
    val cloudTranslateFavoritedButton: String
    val cloudTranslateSavingStage: String
    val cloudTranslateFavoriteSavedMsg: String
    val cloudTranslateFavoriteSaveError: String
    val cloudTranslateOptionalNotePlaceholder: String
    val favoriteCropContentDesc: String
    val customGeminiKeyTitle: String
    val customGeminiKeyDefaultStatus: String
    val customGeminiKeyActiveStatus: (String) -> String
    val customGeminiKeyConfigure: String
    val customGeminiKeyEdit: String
    val customGeminiKeyDialogTitle: String
    val customGeminiKeyDialogBody: String
    val customGeminiKeyFieldLabel: String
    val customGeminiKeyFieldPlaceholder: String
    val customGeminiKeyGetLink: String
    val customGeminiKeyClear: String
    val customGeminiKeyConfirmClearTitle: String
    val customGeminiKeyConfirmClearBody: String
    val customGeminiKeySavedMsg: String
    val customGeminiKeyClearedMsg: String
    val customGeminiKeyInvalidMsg: String
    // Manga series grouping
    val seriesChapterCount: (Int) -> String
    val seriesProgress: (Int, Int) -> String
    val seriesContinueButton: String
    // External document preview & save
    val externalSaveButton: String
    val externalSaveSheetTitle: String
    val externalSaveSheetSubtitle: String
    val externalRenameLabel: String
    val externalSaveModeNew: String
    val externalSaveModeAttach: String
    val externalSaveSectionLabel: String
    val externalSaveNoMangaFolders: String
    val externalSaveSelectSeriesError: String
    val externalSavingProgress: String
    val externalSaveRequiredMsg: String
    val externalUnsavedBadgeDesc: String
    // Panel crop, library sections, rename, custom cover & bulk delete
    val cropPanelActionLabel: String
    val saveCropButton: String
    val savingCropProgress: String
    val cropSavedMsg: String
    val cropSavedLocalOnlyMsg: String
    val cropSaveErrorMsg: String
    val mangaTranslationsSection: String
    val mangaCropsSection: String
    val emptyTranslationsBody: String
    val emptyCropsBody: String
    val fileDeletedBadge: String
    val fileDeletedOpenError: String
    val deleteSavedItemTitle: String
    val deleteSavedItemBody: String
    val renameAction: String
    val renameSeriesAction: String
    val renameDialogTitle: String
    val renameSeriesDialogTitle: String
    val renameFieldLabel: String
    val renamedSuccessMsg: String
    val changeCoverAction: String
    val coverUpdatedMsg: String
    val coverUpdateErrorMsg: String
    val editChaptersAction: String
    val selectAllAction: String
    val deselectAllAction: String
    val deleteSelectedButton: (Int) -> String
    val selectedCountLabel: (Int) -> String
    val bulkDeleteTitle: (Int) -> String
    val bulkDeleteBody: (Int) -> String
    val bulkDeleteSuccessMsg: (Int) -> String

    fun themeName(theme: com.example.data.model.AppTheme): String = when (theme) {
        com.example.data.model.AppTheme.LIGHT -> themeLight
        com.example.data.model.AppTheme.DARK -> themeDark
        com.example.data.model.AppTheme.AUTO -> themeAuto
    }

    fun readingThemeName(theme: ReadingTheme): String = when (theme) {
        ReadingTheme.WHITE -> readingThemeWhite
        ReadingTheme.BLACK -> readingThemeBlack
        ReadingTheme.AMOLED -> readingThemeAmoled
    }

    fun translatorPrefLabel(pref: TranslatorPreference): String = when (pref) {
        TranslatorPreference.ASK -> prefAskLabel
        TranslatorPreference.DEEPL -> prefDeepLLabel
        TranslatorPreference.GOOGLE_TRANSLATE -> prefGoogleLabel
    }

    fun translatorPrefDesc(pref: TranslatorPreference): String = when (pref) {
        TranslatorPreference.ASK -> prefAskDesc
        TranslatorPreference.DEEPL -> prefDeepLDesc
        TranslatorPreference.GOOGLE_TRANSLATE -> prefGoogleDesc
    }
}

private object SpanishStrings : FolioStrings {
    override val language = AppLanguage.ES
    override val libraryTitle = "Folium"
    override val importDocument = "Importar"
    override val search = "Buscar"
    override val searchPlaceholder = "Buscar por título o autor…"
    override val filterAll = "Todos"
    override val filterBooks = "Libros"
    override val filterPdf = "PDF"
    override val filterEpub = "EPUB"
    override val filterCbz = "Manga"
    override val filterFavorites = "Favoritos"
    override val filterAnnotated = "Notas"
    override val moreActions = "Opciones"
    override val moveToBooks = "Mover a Libros"
    override val moveToManga = "Mover a Manga"
    override val movedToBooks: (String) -> String = { title -> "«$title» movido a Libros" }
    override val movedToManga: (String) -> String = { title -> "«$title» movido a Manga" }
    override val addToFavorites = "Añadir a favoritos"
    override val removeFromFavorites = "Quitar de favoritos"
    override val viewGrid = "Cuadrícula"
    override val viewList = "Lista"
    override val settings = "Ajustes"
    override val emptyLibraryTitle = "Tu biblioteca está vacía"
    override val emptyLibraryBody = "Importa un archivo PDF, EPUB o Manga (CBZ) para leer en temas mate, guardar notas y traducir con DeepL o Google Traductor."
    override val noMatchesTitle = "Sin coincidencias"
    override val noMatchesBody = "Prueba con otro filtro o término de búsqueda."
    override val deleteDocumentTitle = "Eliminar documento"
    override val deleteDocumentBody: (String) -> String = { title -> "Se eliminará «$title» y todas sus anotaciones de tu biblioteca local." }
    override val delete = "Eliminar"
    override val close = "Cerrar"
    override val cancel = "Cancelar"
    override val save = "Guardar"
    override val back = "Volver"
    override val loading = "Cargando…"
    override val documentDeleted = "Documento eliminado de la biblioteca"
    override val pageShort: (Int, Int) -> String = { cur, total -> "Pág. $cur/$total" }
    override val chapterShort: (Int, Int) -> String = { cur, total -> "Cap. $cur/$total" }
    override val pageLabel: (Int) -> String = { n -> "Página $n" }
    override val chapterLabel: (Int) -> String = { n -> "Capítulo $n" }
    override val settingsTitle = "Ajustes"
    override val languageLabel = "Idioma"
    override val languageEs = "Español"
    override val languageEn = "English"
    override val pdfDarkFilterTitle = "Invertir PDF en modo oscuro"
    override val pdfDarkFilterSubtitle = "Adapta láminas blancas a fondo oscuro mate"
    override val gesturesSectionTitle = "Gestos de lectura"
    override val tapCornersTitle = "Zonas táctiles para pasar página"
    override val tapCornersSubtitle = "Cápsulas laterales para pasar página"
    override val showTapZonesHint = "Tamaño, posición y transparencia"
    override val tapZonesGuideResetHint = "Podrás ajustar las zonas táctiles al abrir el próximo libro"
    override val foliumFolderSectionTitle = "Carpeta Folium"
    override val foliumFolderAutoScanTitle = "Detectar cambios al iniciar"
    override val foliumFolderAutoScanSubtitle = "Escanea tu carpeta y todas sus subcarpetas al abrir la app para detectar nuevos archivos"
    override val foliumFolderPathLabel: (String) -> String = { path -> "Carpeta: $path" }
    override val foliumFolderLinkButton = "Crear / Vincular carpeta Folium"
    override val foliumFolderLinkedStatus = "Carpeta compartida vinculada"
    override val foliumFolderScanNow = "Escanear ahora"
    override val foliumFolderCreatedMsg: (String) -> String = { path -> "Carpeta Folium lista en $path" }
    override val foliumFolderNewFoundMsg: (Int) -> String = { n -> "$n archivo(s) nuevo(s) detectado(s) en Folium" }
    override val foliumFolderNoNewMsg = "No hay archivos nuevos en la carpeta Folium"
    override val translatorTitle = "Traductor al seleccionar"
    override val translatorSubtitle = "Elige cómo abrir DeepL o Google Traductor cuando selecciones una palabra o frase entera."
    override val translatorDefaultLabel = "Traductor predeterminado"
    override val installedStatus = "Instalado"
    override val notDetectedStatus = "No detectado"
    override val notInstalledApps = "Sin apps instaladas"
    override val translatorNotInstalledTitle: (String) -> String = { name -> "$name no está instalado" }
    override val translatorNotInstalledBody: (String, String) -> String = { name, snippet -> "No encontramos $name en este dispositivo para traducir: «$snippet»." }
    override val useOtherApp: (String) -> String = { name -> "Usar $name" }
    override val openWebTranslator: (String) -> String = { name -> "Traducir en $name Web" }
    override val chooseAnotherApp = "Elegir otra app del teléfono"
    override val playStore = "Play Store"
    override val prefAskLabel = "Preguntar siempre"
    override val prefAskDesc = "Muestra botones directos para DeepL y Google Traductor"
    override val prefDeepLLabel = "DeepL"
    override val prefDeepLDesc = "Envía el texto directamente a DeepL"
    override val prefGoogleLabel = "Google Traductor"
    override val prefGoogleDesc = "Envía el texto directamente a Google Traductor"
    override val googleTranslateName = "Google Traductor"
    override val readingSettingsTitle = "Ajustes de lectura"
    override val fontSizeLabel = "Tamaño de letra"
    override val lineSpacingLabel = "Interlineado"
    override val spacingCompact = "Compacto"
    override val spacingMedium = "Medio"
    override val spacingWide = "Amplio"
    override val readerHint = "Toca una palabra · Doble toque frase · Arrastra los agarradores"
    override val pdfTextHint = "Vista texto · Toca una palabra · Arrastra los agarradores"
    override val selectTextPill = "Seleccionar texto"
    override val pdfNoTextBody = "Esta página no contiene texto extraíble (posible imagen escaneada)."
    override val backToPageMode = "Volver a vista página"
    override val tocTitle = "Índice"
    override val goToPageTitle = "Ir a página"
    override val prevPage = "Página anterior"
    override val nextPage = "Página siguiente"
    override val tapZonesGuideTitle = "Zonas para pasar página"
    override val tapZonesGuideSubtitle = "Ajusta ambos lados juntos o por separado. Arrástralas para moverlas."
    override val tapZoneBothLabel = "Ambos lados"
    override val tapZoneSeparateLabel = "Por separado"
    override val tapZonePrevLabel = "Anterior"
    override val tapZoneNextLabel = "Siguiente"
    override val tapZoneHeightLabel: (Int) -> String = { pct -> "Largo: $pct%" }
    override val tapZoneWidthLabel: (Int) -> String = { pct -> "Ancho: $pct%" }
    override val tapZoneTransparencyLabel: (Int) -> String = { pct -> "Transparencia: $pct%" }
    override val tapZoneResetLabel = "Restablecer"
    override val tapZonesGuideDismiss = "Listo"
    override val noNotesTitle = "Sin notas guardadas"
    override val noNotesBody = "Subraya una cita o guarda una nota en cualquier PDF o EPUB para verla aquí."
    override val wordPill = "Palabra"
    override val sentencePill = "Frase entera"
    override val selectionStartLabel = "Inicio"
    override val selectionEndLabel = "Fin"
    override val expandStartDesc = "Añadir palabra anterior"
    override val shrinkStartDesc = "Quitar primera palabra"
    override val shrinkEndDesc = "Quitar última palabra"
    override val expandEndDesc = "Añadir palabra siguiente"
    override val selectionWordCount: (Int) -> String = { n -> if (n == 1) "1 palabra" else "$n palabras" }
    override val selectionGuideTitle = "Cómo ajustar tu selección"
    override val selectionGuideSubtitle = "Usa los controles de Inicio y Fin para añadir o quitar palabras una a una:"
    override val selectionGuideStartPlus = "Añade la palabra anterior a la izquierda."
    override val selectionGuideStartMinus = "Quita la primera palabra seleccionada."
    override val selectionGuideEndMinus = "Quita la última palabra seleccionada."
    override val selectionGuideEndPlus = "Añade la palabra siguiente a la derecha."
    override val selectionGuideDisabledNote = "Si un botón aparece atenuado, ya llegaste al borde del párrafo o queda una sola palabra. Puedes volver a consultar esto en la Guía interactiva de Folium."
    override val selectionGuideDontRemind = "No recordarme esto otra vez"
    override val selectionGuideGotIt = "Entendido"
    override val annotate = "Anotar"
    override val copy = "Copiar"
    override val copiedToClipboard = "Texto copiado al portapapeles"
    override val closeSelection = "Cerrar selección"
    override val translateWithDeepL = "Traducir (DeepL)"
    override val annotationsTitle: (Int) -> String = { count -> "Anotaciones ($count)" }
    override val addPageNote = "+ Nota aquí"
    override val exportAnnotations = "Exportar anotaciones"
    override val emptyAnnotationsBody = "Toca cualquier palabra o frase del documento para subrayarla, traducirla o guardar una nota."
    override val newAnnotationTitle = "Nueva anotación"
    override val editAnnotationTitle = "Editar anotación"
    override val quoteInputLabel = "Fragmento o cita"
    override val noteInputLabel = "Tu nota"
    override val noteInputPlaceholder = "Escribe una reflexión o definición…"
    override val highlightToneLabel = "Tono de subrayado"
    override val highlight = "Remarcar"
    override val highlightedSavedMsg = "Texto remarcado"
    override val customColorLabel = "Color personalizado"
    override val customColorPickerTitle = "Escoger color"
    override val applyColor = "Aplicar color"
    override val hueLabel = "Tono"
    override val saturationLabel = "Saturación"
    override val brightnessLabel = "Brillo"
    override val translateSaveTipTitle = "Guarda tu traducción en la frase"
    override val translateSaveTipBody = "Al abrir DeepL o Google Traductor, copia la traducción y vuelve a Folium. Detectaremos lo que copiaste para guardarlo sobre la oración remarcada y volver a verlo con un toque."
    override val translateSaveTipGuideHint = "Puedes volver a consultar este consejo en la Guía interactiva de Folium."
    override val translateSaveTipConfirm = "Entendido, traducir"
    override val detectedTranslationTitle = "Traducción detectada"
    override val saveTranslationAction = "Guardar"
    override val editAction = "Editar"
    override val pasteTranslationAction = "Pegar traducción"
    override val translationSavedMsg = "Traducción guardada en la frase"
    override val savedNotePopupTitle = "Nota guardada"
    override val annotationDeleted = "Anotación eliminada"
    override val onboardingTitle = "Bienvenido a Folium"
    override val onboardingSubtitle = "Lector de PDF, EPUB y Manga (CBZ). Así es como funciona:"
    override val onboardingTipLibraryTitle = "Organiza Libros y Manga"
    override val onboardingTipLibraryBody = "Pulsa Libros para desplegar Todos, PDF y EPUB, o usa ⋮ en cualquier tarjeta para mover títulos entre Libros y Manga."
    override val onboardingTipReaderTitle = "Selecciona, remarca y traduce"
    override val onboardingTipReaderBody = "Toca una palabra o frase para remarcarla o enviarla a DeepL/Google. Si copias la traducción y vuelves, Folium te deja guardarla sobre la oración para verla luego con un solo toque."
    override val onboardingTipGesturesTitle = "Zonas táctiles y Notas"
    override val onboardingTipGesturesBody = "Configura las barras laterales invisibles para pasar página y salta desde Notas directo a la página exacta de cada cita."
    override val onboardingTipAutoHideTitle = "Opciones que se ocultan solas"
    override val onboardingTipAutoHideBody = "Al leer, los menús se esconden tras 4 segundos para darte más espacio. Toca la parte superior o inferior de la pantalla para volver a mostrarlos; los botones de cambio de página no los activan."
    override val onboardingFolderTitle = "Carpeta Folium (detección automática)"
    override val onboardingFolderBody = "¿Quieres crear ahora la carpeta Folium o cargar una carpeta existente para que Folium detecte automáticamente tus libros y manga al iniciar?"
    override val onboardingCreateFolderButton = "Crear carpeta Folium"
    override val onboardingLoadFolderButton = "Cargar carpeta existente"
    override val onboardingFolderReadyLabel: (String) -> String = { path -> "Activa en: $path" }
    override val onboardingContinueButton = "Empezar a leer"
    override val onboardingSkipButton = "Ahora no"
    override val themeLabel = "Tema de lectura"
    override val themeLight = "Claro"
    override val themeDark = "Oscuro"
    override val themeAuto = "Auto"
    override val readingThemeWhite = "Blanco"
    override val readingThemeBlack = "Negro"
    override val readingThemeAmoled = "AMOLED"
    override val addBookToFavorites = "Añadir este libro a favoritos"
    override val bookInFavorites = "En favoritos"
    override val ocrActionLabel = "Traducir imagen"
    override val ocrReaderButtonTitle = "Traducir imagen al leer"
    override val ocrReaderButtonSubtitle = "Mostrar el botón para traducir zonas de manga o PDF en la nube"
    override val ocrTranslateImageLabel = "Traducir"
    override val cloudTranslateSheetTitle = "Traducción de imagen"
    override val cloudTranslateSheetSubtitle = "Traducción rápida en la nube con Gemini dentro de Folium."
    override val cloudTranslateStageCropping = "Recortando viñeta…"
    override val cloudTranslateStageSending = "Enviando a Gemini…"
    override val cloudTranslateStageTranslating = "Traduciendo…"
    override val cloudTranslateResultLabel = "Traducción"
    override val cloudTranslateNoTextTitle = "No se detectó texto"
    override val cloudTranslateNoTextBody = "Prueba encuadrando más de cerca el globo o párrafo que quieres traducir."
    override val cloudTranslateErrorTitle = "No se pudo traducir"
    override val cloudTranslateTimeoutError = "La traducción tardó demasiado. Comprueba tu conexión e inténtalo de nuevo."
    override val cloudTranslateGenericError = "Error al traducir la imagen en la nube."
    override val cloudTranslateRetry = "Reintentar"
    override val cloudTranslateCustomKeySubtitle = "Traducción rápida usando tu clave propia de Gemini."
    override val cloudTranslateFavoriteButton = "Guardar en Notas"
    override val cloudTranslateFavoritedButton = "Guardada en Notas"
    override val cloudTranslateSavingStage = "Guardando captura y traducción…"
    override val cloudTranslateFavoriteSavedMsg = "Viñeta guardada en Notas"
    override val cloudTranslateFavoriteSaveError = "No se pudo guardar la captura en Notas."
    override val cloudTranslateOptionalNotePlaceholder = "Añade un comentario opcional…"
    override val favoriteCropContentDesc = "Captura de viñeta guardada"
    override val customGeminiKeyTitle = "Clave propia de Gemini (opcional)"
    override val customGeminiKeyDefaultStatus = "Usando la cuota compartida de Folium. Puedes usar tu propia clave gratuita de Google AI Studio."
    override val customGeminiKeyActiveStatus: (String) -> String = { masked -> "Activa: $masked (cifrada solo en este dispositivo)" }
    override val customGeminiKeyConfigure = "Añadir clave"
    override val customGeminiKeyEdit = "Cambiar"
    override val customGeminiKeyDialogTitle = "Tu clave de Google AI Studio"
    override val customGeminiKeyDialogBody = "Si guardas tu propia clave gratuita, las traducciones de imagen usarán tu cuota en vez de la de Folium. Se guarda cifrada únicamente en este teléfono."
    override val customGeminiKeyFieldLabel = "API Key de Gemini"
    override val customGeminiKeyFieldPlaceholder = "Pega tu clave (AIza…)"
    override val customGeminiKeyGetLink = "Obtener clave en AI Studio"
    override val customGeminiKeyClear = "Eliminar clave"
    override val customGeminiKeyConfirmClearTitle = "¿Eliminar clave de Gemini?"
    override val customGeminiKeyConfirmClearBody = "Se borrará por completo tu clave guardada en este dispositivo y Folium volverá a usar su cuota compartida."
    override val customGeminiKeySavedMsg = "Clave propia guardada de forma segura"
    override val customGeminiKeyClearedMsg = "Clave eliminada. Folium volverá a usar su cuota compartida."
    override val customGeminiKeyInvalidMsg = "No se pudo guardar la clave. Verifica que no esté vacía."
    override val seriesChapterCount: (Int) -> String = { n -> if (n == 1) "1 capítulo" else "$n capítulos" }
    override val seriesProgress: (Int, Int) -> String = { done, total -> "$done/$total leídos" }
    override val seriesContinueButton = "Continuar leyendo"
    override val externalSaveButton = "Guardar"
    override val externalSaveSheetTitle = "Guardar en Folium"
    override val externalSaveSheetSubtitle = "Solo se guardará este archivo. Folium no buscará en la carpeta donde lo descargaste."
    override val externalRenameLabel = "Nombre del archivo"
    override val externalSaveModeNew = "Añadir como nuevo"
    override val externalSaveModeAttach = "Adjuntar a un manga"
    override val externalSaveSectionLabel = "Guardar en"
    override val externalSaveNoMangaFolders = "Todavía no hay mangas en tu carpeta de Folium. Guárdalo como nuevo para crear uno."
    override val externalSaveSelectSeriesError = "Elige el manga al que quieres adjuntar este archivo."
    override val externalSavingProgress = "Guardando en Folium…"
    override val externalSaveRequiredMsg = "Guarda este archivo desde Ajustes para añadir notas o favoritos."
    override val externalUnsavedBadgeDesc = "Archivo externo sin guardar"
    override val cropPanelActionLabel = "Recortar"
    override val saveCropButton = "Guardar recorte"
    override val savingCropProgress = "Guardando recorte…"
    override val cropSavedMsg = "Recorte guardado en la galería y en Manga › Recortes"
    override val cropSavedLocalOnlyMsg = "Recorte guardado en Manga › Recortes"
    override val cropSaveErrorMsg = "No se pudo guardar el recorte."
    override val mangaTranslationsSection = "Traducciones"
    override val mangaCropsSection = "Recortes"
    override val emptyTranslationsBody = "Usa el corazón en una traducción para guardarla aquí con su viñeta y página exacta."
    override val emptyCropsBody = "Usa el botón Recortar al leer un manga para guardar tus paneles favoritos aquí."
    override val fileDeletedBadge = "Archivo eliminado"
    override val fileDeletedOpenError = "Este archivo ya no está en tu biblioteca."
    override val deleteSavedItemTitle = "Eliminar elemento guardado"
    override val deleteSavedItemBody = "Se eliminará este elemento y su imagen guardada. El archivo del manga o libro no se modificará."
    override val renameAction = "Renombrar"
    override val renameSeriesAction = "Renombrar serie"
    override val renameDialogTitle = "Renombrar"
    override val renameSeriesDialogTitle = "Renombrar serie"
    override val renameFieldLabel = "Nuevo nombre"
    override val renamedSuccessMsg = "Nombre actualizado"
    override val changeCoverAction = "Cambiar carátula"
    override val coverUpdatedMsg = "Carátula guardada en Folium"
    override val coverUpdateErrorMsg = "No se pudo actualizar la carátula."
    override val editChaptersAction = "Editar"
    override val selectAllAction = "Todos"
    override val deselectAllAction = "Ninguno"
    override val deleteSelectedButton: (Int) -> String = { n -> "Eliminar ($n)" }
    override val selectedCountLabel: (Int) -> String = { n -> if (n == 1) "1 seleccionado" else "$n seleccionados" }
    override val bulkDeleteTitle: (Int) -> String = { n -> if (n == 1) "¿Eliminar 1 capítulo?" else "¿Eliminar $n capítulos?" }
    override val bulkDeleteBody: (Int) -> String = { n -> "Se eliminará(n) $n archivo(s) de tu biblioteca. Tus traducciones y recortes guardados se conservarán." }
    override val bulkDeleteSuccessMsg: (Int) -> String = { n -> if (n == 1) "1 capítulo eliminado" else "$n capítulos eliminados" }
}

private object EnglishStrings : FolioStrings {
    override val language = AppLanguage.EN
    override val libraryTitle = "Folium"
    override val importDocument = "Import"
    override val search = "Search"
    override val searchPlaceholder = "Search by title or author…"
    override val filterAll = "All"
    override val filterBooks = "Books"
    override val filterPdf = "PDF"
    override val filterEpub = "EPUB"
    override val filterCbz = "Manga"
    override val filterFavorites = "Favorites"
    override val filterAnnotated = "Notes"
    override val moreActions = "Options"
    override val moveToBooks = "Move to Books"
    override val moveToManga = "Move to Manga"
    override val movedToBooks: (String) -> String = { title -> "Moved “$title” to Books" }
    override val movedToManga: (String) -> String = { title -> "Moved “$title” to Manga" }
    override val addToFavorites = "Add to favorites"
    override val removeFromFavorites = "Remove from favorites"
    override val viewGrid = "Grid"
    override val viewList = "List"
    override val settings = "Settings"
    override val emptyLibraryTitle = "Your library is empty"
    override val emptyLibraryBody = "Import a PDF, EPUB, or Manga (CBZ) file to read in matte themes, take notes, and translate with DeepL or Google Translate."
    override val noMatchesTitle = "No matches"
    override val noMatchesBody = "Try a different filter or search query."
    override val deleteDocumentTitle = "Delete document"
    override val deleteDocumentBody: (String) -> String = { title -> "“$title” and all its annotations will be removed from your local library." }
    override val delete = "Delete"
    override val close = "Close"
    override val cancel = "Cancel"
    override val save = "Save"
    override val back = "Back"
    override val loading = "Loading…"
    override val documentDeleted = "Document removed from library"
    override val pageShort: (Int, Int) -> String = { cur, total -> "p. $cur/$total" }
    override val chapterShort: (Int, Int) -> String = { cur, total -> "Ch. $cur/$total" }
    override val pageLabel: (Int) -> String = { n -> "Page $n" }
    override val chapterLabel: (Int) -> String = { n -> "Chapter $n" }
    override val settingsTitle = "Settings"
    override val languageLabel = "Language"
    override val languageEs = "Español"
    override val languageEn = "English"
    override val pdfDarkFilterTitle = "Invert PDF in dark mode"
    override val pdfDarkFilterSubtitle = "Adapts white pages to a soft matte dark tone"
    override val gesturesSectionTitle = "Reading gestures"
    override val tapCornersTitle = "Tap zones to turn pages"
    override val tapCornersSubtitle = "Pill bars along the page edges"
    override val showTapZonesHint = "Size, position & transparency"
    override val tapZonesGuideResetHint = "You can adjust the tap zones next time you open a book"
    override val foliumFolderSectionTitle = "Folium folder"
    override val foliumFolderAutoScanTitle = "Detect new files on startup"
    override val foliumFolderAutoScanSubtitle = "Scans your folder and all nested subfolders on every launch for newly added documents"
    override val foliumFolderPathLabel: (String) -> String = { path -> "Folder: $path" }
    override val foliumFolderLinkButton = "Create / Link Folium folder"
    override val foliumFolderLinkedStatus = "Shared folder linked"
    override val foliumFolderScanNow = "Scan now"
    override val foliumFolderCreatedMsg: (String) -> String = { path -> "Folium folder ready at $path" }
    override val foliumFolderNewFoundMsg: (Int) -> String = { n -> "$n new file(s) detected in Folium" }
    override val foliumFolderNoNewMsg = "No new files found in Folium folder"
    override val translatorTitle = "Translator on selection"
    override val translatorSubtitle = "Choose how to open DeepL or Google Translate when you select a word or sentence."
    override val translatorDefaultLabel = "Default translator"
    override val installedStatus = "Installed"
    override val notDetectedStatus = "Not found"
    override val notInstalledApps = "No apps found"
    override val translatorNotInstalledTitle: (String) -> String = { name -> "$name is not installed" }
    override val translatorNotInstalledBody: (String, String) -> String = { name, snippet -> "$name was not found on this device to translate: “$snippet”." }
    override val useOtherApp: (String) -> String = { name -> "Use $name" }
    override val openWebTranslator: (String) -> String = { name -> "Translate on $name Web" }
    override val chooseAnotherApp = "Choose another app"
    override val playStore = "Play Store"
    override val prefAskLabel = "Always ask"
    override val prefAskDesc = "Show direct buttons for DeepL and Google Translate"
    override val prefDeepLLabel = "DeepL"
    override val prefDeepLDesc = "Send selected text directly to DeepL"
    override val prefGoogleLabel = "Google Translate"
    override val prefGoogleDesc = "Send selected text directly to Google Translate"
    override val googleTranslateName = "Google Translate"
    override val readingSettingsTitle = "Reading settings"
    override val fontSizeLabel = "Font size"
    override val lineSpacingLabel = "Line spacing"
    override val spacingCompact = "Tight"
    override val spacingMedium = "Medium"
    override val spacingWide = "Wide"
    override val readerHint = "Tap a word · Double tap sentence · Drag handles"
    override val pdfTextHint = "Text view · Tap a word · Drag handles"
    override val selectTextPill = "Select text"
    override val pdfNoTextBody = "This page has no extractable text (likely a scanned image)."
    override val backToPageMode = "Back to page view"
    override val tocTitle = "Contents"
    override val goToPageTitle = "Go to page"
    override val prevPage = "Previous page"
    override val nextPage = "Next page"
    override val tapZonesGuideTitle = "Page-turn zones"
    override val tapZonesGuideSubtitle = "Adjust both sides together or separately. Drag either bar to move it."
    override val tapZoneBothLabel = "Both sides"
    override val tapZoneSeparateLabel = "Separate"
    override val tapZonePrevLabel = "Previous"
    override val tapZoneNextLabel = "Next"
    override val tapZoneHeightLabel: (Int) -> String = { pct -> "Length: $pct%" }
    override val tapZoneWidthLabel: (Int) -> String = { pct -> "Width: $pct%" }
    override val tapZoneTransparencyLabel: (Int) -> String = { pct -> "Transparency: $pct%" }
    override val tapZoneResetLabel = "Reset"
    override val tapZonesGuideDismiss = "Done"
    override val noNotesTitle = "No saved notes"
    override val noNotesBody = "Highlight a quote or add a note in any PDF or EPUB to jump straight back to it here."
    override val wordPill = "Word"
    override val sentencePill = "Sentence"
    override val selectionStartLabel = "Start"
    override val selectionEndLabel = "End"
    override val expandStartDesc = "Add previous word"
    override val shrinkStartDesc = "Remove first word"
    override val shrinkEndDesc = "Remove last word"
    override val expandEndDesc = "Add next word"
    override val selectionWordCount: (Int) -> String = { n -> if (n == 1) "1 word" else "$n words" }
    override val selectionGuideTitle = "How to adjust your selection"
    override val selectionGuideSubtitle = "Use the Start and End controls to add or remove words one at a time:"
    override val selectionGuideStartPlus = "Adds the previous word on the left."
    override val selectionGuideStartMinus = "Removes the first selected word."
    override val selectionGuideEndMinus = "Removes the last selected word."
    override val selectionGuideEndPlus = "Adds the next word on the right."
    override val selectionGuideDisabledNote = "If a button looks dimmed, you reached the paragraph edge or only one word remains. You can revisit this anytime in the Folium Interactive Guide."
    override val selectionGuideDontRemind = "Don't remind me again"
    override val selectionGuideGotIt = "Got it"
    override val annotate = "Annotate"
    override val copy = "Copy"
    override val copiedToClipboard = "Copied to clipboard"
    override val closeSelection = "Clear selection"
    override val translateWithDeepL = "Translate (DeepL)"
    override val annotationsTitle: (Int) -> String = { count -> "Annotations ($count)" }
    override val addPageNote = "+ Note here"
    override val exportAnnotations = "Export annotations"
    override val emptyAnnotationsBody = "Tap any word or sentence in the document to highlight, translate, or save a note."
    override val newAnnotationTitle = "New annotation"
    override val editAnnotationTitle = "Edit annotation"
    override val quoteInputLabel = "Excerpt or quote"
    override val noteInputLabel = "Your note"
    override val noteInputPlaceholder = "Write a thought or definition…"
    override val highlightToneLabel = "Highlight tone"
    override val highlight = "Highlight"
    override val highlightedSavedMsg = "Text highlighted"
    override val customColorLabel = "Custom color"
    override val customColorPickerTitle = "Pick a color"
    override val applyColor = "Apply color"
    override val hueLabel = "Hue"
    override val saturationLabel = "Saturation"
    override val brightnessLabel = "Brightness"
    override val translateSaveTipTitle = "Save your translation on the sentence"
    override val translateSaveTipBody = "When DeepL or Google Translate opens, copy the translation and return to Folium. We'll detect what you copied so you can save it on the highlighted sentence and read it again with one tap."
    override val translateSaveTipGuideHint = "You can revisit this tip anytime in the Folium Interactive Guide."
    override val translateSaveTipConfirm = "Got it, translate"
    override val detectedTranslationTitle = "Translation detected"
    override val saveTranslationAction = "Save"
    override val editAction = "Edit"
    override val pasteTranslationAction = "Paste translation"
    override val translationSavedMsg = "Translation saved on sentence"
    override val savedNotePopupTitle = "Saved note"
    override val annotationDeleted = "Annotation deleted"
    override val onboardingTitle = "Welcome to Folium"
    override val onboardingSubtitle = "Reader for PDF, EPUB, and Manga (CBZ). Here is how it works:"
    override val onboardingTipLibraryTitle = "Organize Books & Manga"
    override val onboardingTipLibraryBody = "Tap Books to smoothly expand All, PDF, and EPUB filters, or open ⋮ on any card to move items between Books and Manga."
    override val onboardingTipReaderTitle = "Select, highlight & translate"
    override val onboardingTipReaderBody = "Tap a word or sentence to highlight it or send to DeepL/Google. Copy the translation and return to save it right on the sentence for one-tap viewing later."
    override val onboardingTipGesturesTitle = "Edge tap zones & Notes"
    override val onboardingTipGesturesBody = "Customize thin edge bars to turn pages and tap any quote in Notes to jump straight to that exact page."
    override val onboardingTipAutoHideTitle = "Auto-hiding controls"
    override val onboardingTipAutoHideBody = "While reading, the controls fade out after 4 seconds for distraction-free reading. Tap the top or bottom of the screen to show them again; page-turn buttons will not trigger them."
    override val onboardingFolderTitle = "Folium folder (auto-detection)"
    override val onboardingFolderBody = "Want to create the Folium folder now or load an existing folder so Folium automatically scans for new books and manga at startup?"
    override val onboardingCreateFolderButton = "Create Folium folder"
    override val onboardingLoadFolderButton = "Load existing folder"
    override val onboardingFolderReadyLabel: (String) -> String = { path -> "Active at: $path" }
    override val onboardingContinueButton = "Start reading"
    override val onboardingSkipButton = "Not now"
    override val themeLabel = "Reading theme"
    override val themeLight = "Light"
    override val themeDark = "Dark"
    override val themeAuto = "Auto"
    override val readingThemeWhite = "White"
    override val readingThemeBlack = "Black"
    override val readingThemeAmoled = "AMOLED"
    override val addBookToFavorites = "Add this book to favorites"
    override val bookInFavorites = "In favorites"
    override val ocrActionLabel = "Translate image"
    override val ocrReaderButtonTitle = "Image translate while reading"
    override val ocrReaderButtonSubtitle = "Show the cloud translate button on manga and PDF pages"
    override val ocrTranslateImageLabel = "Translate"
    override val cloudTranslateSheetTitle = "Image translation"
    override val cloudTranslateSheetSubtitle = "Fast cloud translation powered by Gemini inside Folium."
    override val cloudTranslateStageCropping = "Cropping panel…"
    override val cloudTranslateStageSending = "Sending to Gemini…"
    override val cloudTranslateStageTranslating = "Translating…"
    override val cloudTranslateResultLabel = "Translation"
    override val cloudTranslateNoTextTitle = "No text detected"
    override val cloudTranslateNoTextBody = "Try framing the speech bubble or paragraph more tightly."
    override val cloudTranslateErrorTitle = "Could not translate"
    override val cloudTranslateTimeoutError = "Translation timed out. Check your connection and try again."
    override val cloudTranslateGenericError = "Failed to translate image in the cloud."
    override val cloudTranslateRetry = "Retry"
    override val cloudTranslateCustomKeySubtitle = "Fast translation using your own Gemini key."
    override val cloudTranslateFavoriteButton = "Save to Notes"
    override val cloudTranslateFavoritedButton = "Saved to Notes"
    override val cloudTranslateSavingStage = "Saving capture & translation…"
    override val cloudTranslateFavoriteSavedMsg = "Panel saved to Notes"
    override val cloudTranslateFavoriteSaveError = "Could not save the panel capture to Notes."
    override val cloudTranslateOptionalNotePlaceholder = "Add an optional note…"
    override val favoriteCropContentDesc = "Saved panel capture"
    override val customGeminiKeyTitle = "Custom Gemini key (optional)"
    override val customGeminiKeyDefaultStatus = "Using Folium's shared quota. You can enter your own free Google AI Studio key instead."
    override val customGeminiKeyActiveStatus: (String) -> String = { masked -> "Active: $masked (encrypted on this device)" }
    override val customGeminiKeyConfigure = "Add key"
    override val customGeminiKeyEdit = "Change"
    override val customGeminiKeyDialogTitle = "Your Google AI Studio key"
    override val customGeminiKeyDialogBody = "When set, image translations use your own free quota instead of Folium's. Your key is stored encrypted solely on this device."
    override val customGeminiKeyFieldLabel = "Gemini API Key"
    override val customGeminiKeyFieldPlaceholder = "Paste your key (AIza…)"
    override val customGeminiKeyGetLink = "Get a key in AI Studio"
    override val customGeminiKeyClear = "Remove key"
    override val customGeminiKeyConfirmClearTitle = "Remove Gemini key?"
    override val customGeminiKeyConfirmClearBody = "Your stored API key will be completely erased from this device and Folium will switch back to its shared quota."
    override val customGeminiKeySavedMsg = "Custom key saved securely"
    override val customGeminiKeyClearedMsg = "Key removed. Folium will use its shared quota again."
    override val customGeminiKeyInvalidMsg = "Could not save key. Make sure it is not empty."
    override val seriesChapterCount: (Int) -> String = { n -> if (n == 1) "1 chapter" else "$n chapters" }
    override val seriesProgress: (Int, Int) -> String = { done, total -> "$done/$total read" }
    override val seriesContinueButton = "Continue reading"
    override val externalSaveButton = "Save"
    override val externalSaveSheetTitle = "Save to Folium"
    override val externalSaveSheetSubtitle = "Only this file will be saved. Folium will not scan the folder it came from."
    override val externalRenameLabel = "File name"
    override val externalSaveModeNew = "Save as new"
    override val externalSaveModeAttach = "Attach to manga"
    override val externalSaveSectionLabel = "Save to"
    override val externalSaveNoMangaFolders = "No manga folders exist in Folium yet. Save this file as new first."
    override val externalSaveSelectSeriesError = "Select a manga to attach this file to."
    override val externalSavingProgress = "Saving to Folium…"
    override val externalSaveRequiredMsg = "Save this file from Settings first to add notes or favorites."
    override val externalUnsavedBadgeDesc = "Unsaved external file"
    override val cropPanelActionLabel = "Crop"
    override val saveCropButton = "Save crop"
    override val savingCropProgress = "Saving crop…"
    override val cropSavedMsg = "Crop saved to Gallery and Manga › Crops"
    override val cropSavedLocalOnlyMsg = "Crop saved to Manga › Crops"
    override val cropSaveErrorMsg = "Could not save panel crop."
    override val mangaTranslationsSection = "Translations"
    override val mangaCropsSection = "Crops"
    override val emptyTranslationsBody = "Tap the heart on a translation to save it here with its panel and exact page."
    override val emptyCropsBody = "Use the Crop button while reading a manga to save favorite panels here."
    override val fileDeletedBadge = "File removed"
    override val fileDeletedOpenError = "This file is no longer in your library."
    override val deleteSavedItemTitle = "Delete saved item"
    override val deleteSavedItemBody = "This will delete the saved entry and its image. Your book or manga file will not be affected."
    override val renameAction = "Rename"
    override val renameSeriesAction = "Rename series"
    override val renameDialogTitle = "Rename"
    override val renameSeriesDialogTitle = "Rename series"
    override val renameFieldLabel = "New name"
    override val renamedSuccessMsg = "Name updated"
    override val changeCoverAction = "Change cover"
    override val coverUpdatedMsg = "Cover saved inside Folium"
    override val coverUpdateErrorMsg = "Could not update the cover."
    override val editChaptersAction = "Edit"
    override val selectAllAction = "All"
    override val deselectAllAction = "None"
    override val deleteSelectedButton: (Int) -> String = { n -> "Delete ($n)" }
    override val selectedCountLabel: (Int) -> String = { n -> if (n == 1) "1 selected" else "$n selected" }
    override val bulkDeleteTitle: (Int) -> String = { n -> if (n == 1) "Delete 1 chapter?" else "Delete $n chapters?" }
    override val bulkDeleteBody: (Int) -> String = { n -> "$n file(s) will be removed from your library. Saved translations and crops will be preserved." }
    override val bulkDeleteSuccessMsg: (Int) -> String = { n -> if (n == 1) "1 chapter removed" else "$n chapters removed" }
}

fun stringsFor(language: AppLanguage): FolioStrings = when (language) {
    AppLanguage.ES -> SpanishStrings
    AppLanguage.EN -> EnglishStrings
}

val LocalFolioStrings = compositionLocalOf<FolioStrings> { EnglishStrings }
