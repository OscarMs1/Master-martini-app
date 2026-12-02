package cl.duoc.mastermartini.domain.validation

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Resultado de validar un campo: válido, o inválido con un mensaje para mostrar bajo el campo. */
data class ValidationResult(val isValid: Boolean, val error: String? = null) {
    companion object {
        val Ok = ValidationResult(true)
        fun fail(message: String) = ValidationResult(false, message)
    }
}

/**
 * Estado de un campo de texto en un formulario.
 * - [touched]: el usuario ya interactuó con el campo (no mostramos errores antes de eso).
 * - [error]: mensaje a mostrar; null si es válido.
 */
data class FieldState(
    val value: String = "",
    val error: String? = null,
    val touched: Boolean = false,
) {
    val showError: Boolean get() = touched && error != null
    val showSuccess: Boolean get() = touched && error == null && value.isNotBlank()

    /** Nuevo valor + validación inmediata (el error solo se ve si el campo ya fue "tocado"). */
    fun update(newValue: String, rule: (String) -> ValidationResult) =
        copy(value = newValue, error = rule(newValue).error)

    /** Marca el campo como tocado y lo valida (al perder foco o al enviar). */
    fun touch(rule: (String) -> ValidationResult) =
        copy(touched = true, error = rule(value).error)
}

/**
 * LÓGICA DE VALIDACIÓN CENTRALIZADA.
 * Funciones puras, sin dependencias de Android ni de Compose: las usan todos los
 * ViewModels y se prueban con tests unitarios (ver src/test).
 * Si mañana Master Martini cambia una regla (ej. largo mínimo de contraseña),
 * se cambia solo aquí.
 */
object Validators {

    private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val NAME_REGEX = Regex("^[A-Za-zÁÉÍÓÚÜÑáéíóúüñ' ]+$")

    fun name(value: String): ValidationResult {
        val v = value.trim()
        return when {
            v.isEmpty() -> ValidationResult.fail("Ingresa tu nombre")
            !NAME_REGEX.matches(v) -> ValidationResult.fail("Usa solo letras y espacios")
            v.split(" ").filter { it.isNotBlank() }.size < 2 -> ValidationResult.fail("Ingresa nombre y apellido")
            v.length > 60 -> ValidationResult.fail("Máximo 60 caracteres")
            else -> ValidationResult.Ok
        }
    }

    /**
     * Quita lo que no puede ir en un correo pero el teclado a veces inserta sin que se vea:
     * espacios (incluido el no separable), caracteres invisibles (U+200B, U+FEFF…) y variantes
     * de ancho completo ("＠" → "@").
     */
    fun cleanEmail(value: String): String =
        java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFKC)
            .filterNot { it.isWhitespace() || it.isISOControl() || Character.getType(it) == Character.FORMAT.toInt() }

    fun email(value: String): ValidationResult {
        val v = cleanEmail(value)
        return when {
            v.isEmpty() -> ValidationResult.fail("Ingresa tu correo")
            !EMAIL_REGEX.matches(v) -> ValidationResult.fail("Formato inválido (ej: correo@ejemplo.cl)")
            else -> ValidationResult.Ok
        }
    }

    /** Celular chileno: +56 9 XXXX XXXX (se aceptan espacios y guiones). */
    fun phone(value: String): ValidationResult {
        val digits = value.filter { it.isDigit() }
        val local = if (digits.startsWith("56")) digits.drop(2) else digits
        return when {
            value.isBlank() -> ValidationResult.fail("Ingresa tu teléfono")
            value.any { !(it.isDigit() || it == '+' || it == ' ' || it == '-') } ->
                ValidationResult.fail("Solo números, espacios y +")
            local.length != 9 || !local.startsWith("9") ->
                ValidationResult.fail("Debe ser un celular válido: +56 9 1234 5678")
            else -> ValidationResult.Ok
        }
    }

    /** Misma regla que el backend: 10 a 72 caracteres, con letras y números. */
    fun password(value: String): ValidationResult = when {
        value.isEmpty() -> ValidationResult.fail("Crea una contraseña")
        value.length < 10 -> ValidationResult.fail("Mínimo 10 caracteres")
        value.length > 72 -> ValidationResult.fail("Máximo 72 caracteres")
        value.none { it.isDigit() } -> ValidationResult.fail("Incluye al menos un número")
        value.none { it.isLetter() } -> ValidationResult.fail("Incluye al menos una letra")
        else -> ValidationResult.Ok
    }

    /** RUN chileno con dígito verificador (módulo 11), igual que el backend. Ej: 12.345.678-5 */
    fun run(value: String): ValidationResult {
        val run = value.replace(".", "").replace("-", "").replace(" ", "").uppercase()
        if (value.isBlank()) return ValidationResult.fail("Ingresa tu RUN")
        if (!Regex("[0-9]{7,8}[0-9K]").matches(run)) return ValidationResult.fail("Formato: 12.345.678-5")
        var sum = 0
        var factor = 2
        for (i in run.length - 2 downTo 0) {
            sum += (run[i] - '0') * factor
            factor = if (factor == 7) 2 else factor + 1
        }
        val expected = when (val r = 11 - sum % 11) { 11 -> '0'; 10 -> 'K'; else -> '0' + r }
        return if (run.last() == expected) ValidationResult.Ok else ValidationResult.fail("RUN inválido: revisa el dígito verificador")
    }

    fun passwordConfirmation(password: String, confirmation: String): ValidationResult = when {
        confirmation.isEmpty() -> ValidationResult.fail("Repite tu contraseña")
        password != confirmation -> ValidationResult.fail("Las contraseñas no coinciden")
        else -> ValidationResult.Ok
    }

    /** Para el login solo pedimos que no esté vacía (no revelamos reglas). */
    fun loginPassword(value: String): ValidationResult =
        if (value.isEmpty()) ValidationResult.fail("Ingresa tu contraseña") else ValidationResult.Ok

    fun <T> selected(value: T?, message: String): ValidationResult =
        if (value == null) ValidationResult.fail(message) else ValidationResult.Ok

    fun atLeast(items: Collection<*>, min: Int, message: String): ValidationResult =
        if (items.size < min) ValidationResult.fail(message) else ValidationResult.Ok

    fun acceptedTerms(accepted: Boolean): ValidationResult =
        if (!accepted) ValidationResult.fail("Debes aceptar para crear tu cuenta") else ValidationResult.Ok

    fun quantity(value: String, max: Int = 999): ValidationResult {
        val n = value.trim().toIntOrNull()
        return when {
            value.isBlank() -> ValidationResult.fail("Ingresa una cantidad")
            n == null -> ValidationResult.fail("Debe ser un número entero")
            n < 1 -> ValidationResult.fail("Mínimo 1 unidad")
            n > max -> ValidationResult.fail("Máximo $max unidades")
            else -> ValidationResult.Ok
        }
    }

    fun address(value: String): ValidationResult {
        val v = value.trim()
        return when {
            v.isEmpty() -> ValidationResult.fail("Ingresa la dirección de despacho")
            v.length < 6 -> ValidationResult.fail("Dirección demasiado corta")
            v.none { it.isDigit() } -> ValidationResult.fail("Incluye el número de la calle")
            v.length > 120 -> ValidationResult.fail("Máximo 120 caracteres")
            else -> ValidationResult.Ok
        }
    }

    fun required(value: String, message: String, min: Int = 2): ValidationResult = when {
        value.isBlank() -> ValidationResult.fail(message)
        value.trim().length < min -> ValidationResult.fail("Mínimo $min caracteres")
        else -> ValidationResult.Ok
    }

    /** El valor debe ser una de las opciones permitidas (ej. comuna de la lista). */
    fun oneOf(value: String, options: List<String>, message: String): ValidationResult = when {
        value.isBlank() -> ValidationResult.fail(message)
        options.none { it.equals(value.trim(), ignoreCase = true) } -> ValidationResult.fail("Elige una opción de la lista")
        else -> ValidationResult.Ok
    }

    fun optionalText(value: String, max: Int = 300): ValidationResult =
        if (value.length > max) ValidationResult.fail("Máximo $max caracteres (${value.length}/$max)")
        else ValidationResult.Ok

    /**
     * Fecha de despacho o asesoría: desde mañana, máximo 60 días, de lunes a sábado.
     * @param millisUtc valor que entrega el DatePicker de Material 3 (medianoche UTC).
     */
    fun futureWorkingDate(millisUtc: Long?, today: LocalDate = LocalDate.now()): ValidationResult {
        if (millisUtc == null) return ValidationResult.fail("Selecciona una fecha")
        val date = Instant.ofEpochMilli(millisUtc).atZone(ZoneOffset.UTC).toLocalDate()
        return when {
            !date.isAfter(today) -> ValidationResult.fail("Elige una fecha desde mañana")
            date.isAfter(today.plusDays(60)) -> ValidationResult.fail("Máximo 60 días de anticipación")
            date.dayOfWeek == DayOfWeek.SUNDAY -> ValidationResult.fail("No atendemos domingos")
            else -> ValidationResult.Ok
        }
    }

    /**
     * Fecha preferida de una asesoría (igual que el backend): día hábil de lunes a viernes,
     * desde mañana y hasta 90 días.
     */
    fun advisoryDate(millisUtc: Long?, today: LocalDate = LocalDate.now()): ValidationResult {
        if (millisUtc == null) return ValidationResult.fail("Selecciona una fecha")
        val date = Instant.ofEpochMilli(millisUtc).atZone(ZoneOffset.UTC).toLocalDate()
        return when {
            !date.isAfter(today) -> ValidationResult.fail("Elige una fecha desde mañana")
            date.isAfter(today.plusDays(90)) -> ValidationResult.fail("Máximo 90 días de anticipación")
            date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY ->
                ValidationResult.fail("Las asesorías son de lunes a viernes")
            else -> ValidationResult.Ok
        }
    }

    // ----- Formularios de administración (mismas reglas que el backend) -----

    /** Texto obligatorio entre [min] y [max] caracteres. */
    fun length(value: String, min: Int, max: Int, emptyMessage: String): ValidationResult {
        val v = value.trim()
        return when {
            v.isEmpty() -> ValidationResult.fail(emptyMessage)
            v.length < min -> ValidationResult.fail("Mínimo $min caracteres")
            v.length > max -> ValidationResult.fail("Máximo $max caracteres (${v.length}/$max)")
            else -> ValidationResult.Ok
        }
    }

    private val SLUG_REGEX = Regex("^[a-z0-9]+(-[a-z0-9]+)*$")

    /** Identificador del contenido: opcional (el backend lo genera desde el título). */
    fun slug(value: String): ValidationResult {
        val v = value.trim()
        return when {
            v.isEmpty() -> ValidationResult.Ok
            v.length > 80 -> ValidationResult.fail("Máximo 80 caracteres")
            !SLUG_REGEX.matches(v) -> ValidationResult.fail("Solo minúsculas, números y guiones (ej: r-kuchen)")
            else -> ValidationResult.Ok
        }
    }

    /** Imagen, video o fuente: opcional, ruta del backend (/api/v1/…) o URL https, máximo 500. */
    fun mediaUrl(value: String): ValidationResult {
        val v = value.trim()
        return when {
            v.isEmpty() -> ValidationResult.Ok
            v.length > 500 -> ValidationResult.fail("Máximo 500 caracteres")
            v.any { it.isWhitespace() } -> ValidationResult.fail("La dirección no puede tener espacios")
            !(v.startsWith("/api/v1/") || (v.startsWith("https://") && v.length > 10)) ->
                ValidationResult.fail("Usa una dirección https:// o sube el archivo")
            else -> ValidationResult.Ok
        }
    }

    /**
     * Lista de pasos, módulos o ingredientes: entre [min] y [max] elementos no vacíos de
     * hasta [maxLength] caracteres cada uno.
     */
    fun items(values: List<String>, min: Int, max: Int, maxLength: Int, what: String): ValidationResult {
        val filled = values.map { it.trim() }.filter { it.isNotEmpty() }
        return when {
            filled.size < min -> ValidationResult.fail("Agrega al menos $min $what")
            filled.size > max -> ValidationResult.fail("Máximo $max $what")
            filled.any { it.length > maxLength } -> ValidationResult.fail("Cada uno admite hasta $maxLength caracteres")
            else -> ValidationResult.Ok
        }
    }

    /** Número entero dentro de un rango (duración de la asesoría en minutos). */
    fun intRange(value: String, min: Int, max: Int, emptyMessage: String): ValidationResult {
        val n = value.trim().toIntOrNull()
        return when {
            value.isBlank() -> ValidationResult.fail(emptyMessage)
            n == null -> ValidationResult.fail("Debe ser un número entero")
            n < min || n > max -> ValidationResult.fail("Entre $min y $max")
            else -> ValidationResult.Ok
        }
    }
}
