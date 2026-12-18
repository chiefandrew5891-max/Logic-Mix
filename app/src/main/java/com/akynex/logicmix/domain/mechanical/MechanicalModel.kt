package com.akynex.logicmix.domain.mechanical

import com.akynex.logicmix.domain.help.Loc
import com.akynex.logicmix.domain.help.loc

/** Thematic groups of the Mechanical Logic catalog (owner's recovered catalog, stage ML-0). */
enum class MechanicalGroup(val title: Loc) {
    DEVICES(loc("Mechanical devices", "Механічні пристрої", "Механические устройства", "Dispositivi meccanici", "Dispositivos mecánicos", "Mechanische Geräte", "Dispositifs mécaniques")),
    OPTICS(loc("Optics and light", "Оптика та світло", "Оптика и свет", "Ottica e luce", "Óptica y luz", "Optik und Licht", "Optique et lumière")),
    FLUIDS(loc("Liquids and hydraulics", "Рідини та гідравліка", "Жидкости и гидравлика", "Liquidi e idraulica", "Líquidos e hidráulica", "Flüssigkeiten und Hydraulik", "Liquides et hydraulique")),
    ELECTRICITY(loc("Electricity and networks", "Електрика та мережі", "Электричество и сети", "Elettricità e reti", "Electricidad y redes", "Elektrik und Netze", "Électricité et réseaux")),
    PHYSICS(loc("Physical processes", "Фізичні процеси", "Физические процессы", "Processi fisici", "Procesos físicos", "Physikalische Vorgänge", "Processus physiques")),
    SPATIAL(loc("Spatial mechanisms", "Просторові механізми", "Пространственные механизмы", "Meccanismi spaziali", "Mecanismos espaciales", "Räumliche Mechanismen", "Mécanismes spatiaux")),
}

/** Implementation status; only [AVAILABLE] mechanics may reach Career, Endless or Arcade. Order = maturity. */
enum class MechanicalStatus(val title: Loc) {
    PLANNED(loc("Planned", "Заплановано", "Запланировано", "Pianificato", "Planificado", "Geplant", "Prévu")),
    IN_DEVELOPMENT(loc("In development", "У розробці", "В разработке", "In sviluppo", "En desarrollo", "In Entwicklung", "En développement")),
    DEBUG_READY(loc("Ready for testing", "Готово до тестів", "Готово к тестам", "Pronto per i test", "Listo para pruebas", "Testbereit", "Prêt pour les tests")),
    VERIFIED(loc("Verified", "Перевірено", "Проверено", "Verificato", "Verificado", "Geprüft", "Vérifié")),
    AVAILABLE(loc("Available", "Доступно", "Доступно", "Disponibile", "Disponible", "Verfügbar", "Disponible"));

    /** Playable from the debug Test Mode catalog. */
    val isTestable: Boolean get() = this >= DEBUG_READY

    /** Offered in regular game modes. */
    val isInGameModes: Boolean get() = this == AVAILABLE
}

/** Difficulty levels D1..D5 shared by every mechanic. */
object MechanicalDifficulty {
    val LEVELS: IntRange = 1..5
    fun label(level: Int) = "D$level"
}

/**
 * One planned mechanic. [id] is stable and never reused, [catalogNo] is the number in the historical 50-puzzle catalog.
 * [transferProposed] marks a mechanic proposed for transfer from another category (not yet confirmed).
 */
class MechanicalMechanic(
    val id: String,
    val catalogNo: Int,
    val group: MechanicalGroup,
    val title: Loc,
    val summary: Loc,
    val status: MechanicalStatus = MechanicalStatus.PLANNED,
    val transferProposed: Boolean = false,
)
