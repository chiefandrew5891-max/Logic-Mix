package com.akynex.logicmix.domain.visual.matrix2

/** One task as shown in one language (task x 7 languages = 350 representations). */
class MxRepresentation(val lang: String, val taskId: String, val title: String, val prompt: String, val hints: List<String>)

object MxText {
    val LANGUAGES = listOf("en", "uk", "ru", "it", "es", "de", "fr")

    private fun l(en: String, uk: String, ru: String, it: String, es: String, de: String, fr: String) = listOf(en, uk, ru, it, es, de, fr)

    private val prompt = l(
        "Choose the piece that completes the matrix", "Оберіть елемент, що завершує матрицю", "Выберите элемент, который завершает матрицу",
        "Scegli il pezzo che completa la matrice", "Elige la pieza que completa la matriz", "Wähle das Teil, das die Matrix vervollständigt", "Choisissez la pièce qui complète la matrice",
    )

    private val levelName = l("Level", "Рівень", "Уровень", "Livello", "Nivel", "Stufe", "Niveau")

    private val families = mapOf(
        MxFamily.M1_FORMS to l("Forms", "Форми", "Формы", "Forme", "Formas", "Formen", "Formes"),
        MxFamily.M2_RINGS to l("Rings", "Кільця", "Кольца", "Anelli", "Anillos", "Ringe", "Anneaux"),
        MxFamily.M3_SECTORS to l("Sectors", "Сектори", "Секторы", "Settori", "Sectores", "Sektoren", "Secteurs"),
        MxFamily.M4_STARS to l("Stars", "Зірки", "Звёзды", "Stelle", "Estrellas", "Sterne", "Étoiles"),
        MxFamily.M5_GRAPHS to l("Graphs", "Графи", "Графы", "Grafi", "Grafos", "Graphen", "Graphes"),
        MxFamily.M6_LAYERS to l("Layers", "Шари", "Слои", "Strati", "Capas", "Schichten", "Couches"),
    )

    private val attrs = mapOf(
        MxAttr.SHAPE to l("the shape", "форма", "форма", "la forma", "la forma", "die Form", "la forme"),
        MxAttr.COUNT to l("the number of elements", "кількість елементів", "количество элементов", "il numero di elementi", "la cantidad de elementos", "die Anzahl der Elemente", "le nombre d'éléments"),
        MxAttr.ROTATION to l("the rotation", "поворот", "поворот", "la rotazione", "el giro", "die Drehung", "la rotation"),
        MxAttr.SIZE to l("the size", "розмір", "размер", "la dimensione", "el tamaño", "die Größe", "la taille"),
        MxAttr.FILL to l("the fill", "заповнення", "заполнение", "il riempimento", "el relleno", "die Füllung", "le remplissage"),
        MxAttr.MASK to l("the layered sectors", "шарові сектори", "слоистые секторы", "i settori sovrapposti", "los sectores superpuestos", "die überlagerten Sektoren", "les secteurs superposés"),
    )

    private val kinds = mapOf(
        MxKind.STEP to l("changes by a fixed step along rows and columns", "змінюється на сталий крок по рядках і стовпцях", "меняется на постоянный шаг по строкам и столбцам", "cambia di un passo fisso lungo righe e colonne", "cambia en un paso fijo por filas y columnas", "ändert sich um einen festen Schritt in Zeilen und Spalten", "change d'un pas fixe selon les lignes et les colonnes"),
        MxKind.LATIN to l("shows every value once in each row and column", "містить кожне значення по одному разу в кожному рядку й стовпці", "содержит каждое значение по одному разу в каждой строке и столбце", "mostra ogni valore una volta per riga e colonna", "muestra cada valor una vez por fila y columna", "zeigt jeden Wert einmal pro Zeile und Spalte", "montre chaque valeur une fois par ligne et par colonne"),
        MxKind.SUM to l("the third cell adds the first two", "третя клітинка — сума перших двох", "третья клетка — сумма первых двух", "la terza cella somma le prime due", "la tercera casilla suma las dos primeras", "die dritte Zelle addiert die ersten beiden", "la troisième case additionne les deux premières"),
        MxKind.DIFF to l("the third cell subtracts the second from the first", "третя клітинка — різниця перших двох", "третья клетка — разность первых двух", "la terza cella sottrae la seconda dalla prima", "la tercera casilla resta la segunda de la primera", "die dritte Zelle zieht die zweite von der ersten ab", "la troisième case soustrait la deuxième de la première"),
        MxKind.ROW_CONST to l("stays the same inside a row", "однакове всередині рядка", "одинаково внутри строки", "resta uguale dentro la riga", "es igual dentro de la fila", "bleibt innerhalb der Zeile gleich", "reste identique dans une ligne"),
        MxKind.UNION to l("the third cell is the union of the first two", "третя клітинка — об'єднання перших двох", "третья клетка — объединение первых двух", "la terza cella è l'unione delle prime due", "la tercera casilla es la unión de las dos primeras", "die dritte Zelle ist die Vereinigung der ersten beiden", "la troisième case est la réunion des deux premières"),
        MxKind.INTERSECTION to l("the third cell is the intersection of the first two", "третя клітинка — перетин перших двох", "третья клетка — пересечение первых двух", "la terza cella è l'intersezione delle prime due", "la tercera casilla es la intersección de las dos primeras", "die dritte Zelle ist der Schnitt der ersten beiden", "la troisième case est l'intersection des deux premières"),
        MxKind.DIFFERENCE to l("the third cell is the first minus the second", "третя клітинка — перша без другої", "третья клетка — первая без второй", "la terza cella è la prima meno la seconda", "la tercera casilla es la primera menos la segunda", "die dritte Zelle ist die erste ohne die zweite", "la troisième case est la première privée de la deuxième"),
        MxKind.XOR to l("the third cell keeps what differs between the first two", "третя клітинка зберігає відмінності перших двох", "третья клетка сохраняет различия первых двух", "la terza cella conserva ciò che differisce tra le prime due", "la tercera casilla conserva lo que difiere entre las dos primeras", "die dritte Zelle behält, was die ersten beiden unterscheidet", "la troisième case garde ce qui diffère entre les deux premières"),
        MxKind.ROTATE to l("turns by the same step from cell to cell", "повертається на однаковий крок від клітинки до клітинки", "поворачивается на одинаковый шаг от клетки к клетке", "ruota dello stesso passo da cella a cella", "gira el mismo paso de casilla en casilla", "dreht sich von Zelle zu Zelle um denselben Schritt", "tourne du même pas d'une case à l'autre"),
    )

    private val hint1 = l("Look at what changes:", "Зверніть увагу, що змінюється:", "Обратите внимание, что меняется:", "Guarda cosa cambia:", "Fíjate en lo que cambia:", "Achte darauf, was sich ändert:", "Observez ce qui change :")
    private val hint2 = l("The rule:", "Правило:", "Правило:", "La regola:", "La regla:", "Die Regel:", "La règle :")
    private val hint3 = l("Apply the rule to the last row or column and compare every option; a wrong option breaks it in at least one property.",
        "Застосуйте правило до останнього рядка або стовпця й порівняйте кожен варіант: хибний порушує його хоча б в одній ознаці.",
        "Примените правило к последней строке или столбцу и сравните каждый вариант: неверный нарушает его хотя бы в одном признаке.",
        "Applica la regola all'ultima riga o colonna e confronta ogni opzione: quella sbagliata la rompe in almeno una proprietà.",
        "Aplica la regla a la última fila o columna y compara cada opción: la incorrecta la rompe en al menos una propiedad.",
        "Wende die Regel auf die letzte Zeile oder Spalte an und vergleiche jede Option: Eine falsche verletzt sie in mindestens einer Eigenschaft.",
        "Appliquez la règle à la dernière ligne ou colonne et comparez chaque option : une mauvaise option la brise sur au moins une propriété.")

    fun represent(t: MxTask, lang: String): MxRepresentation {
        val i = LANGUAGES.indexOf(lang).also { require(it >= 0) { "unsupported language $lang" } }
        val list = t.rules.map { attrs.getValue(it.attr)[i] }.distinct().joinToString(", ")
        val rules = t.rules.joinToString("; ") { attrs.getValue(it.attr)[i] + " — " + kinds.getValue(it.kind)[i] }
        return MxRepresentation(
            lang, t.id, "${families.getValue(t.family)[i]} · ${levelName[i]} ${t.level}", prompt[i],
            listOf("${hint1[i]} $list.", "${hint2[i]} $rules.", hint3[i]),
        )
    }

    fun all(tasks: List<MxTask>): List<MxRepresentation> = tasks.flatMap { t -> LANGUAGES.map { represent(t, it) } }
}
