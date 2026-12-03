package com.example.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class StudentProfileJson(
    val id: String = "",
    val nome: String = "",
    val email: String = "",
    val turma: String = "6º D",
    val escola: String = "Escola Estadual",
    val progresso: Map<String, Map<String, List<String>>> = emptyMap(),
    @SerialName("senhaHash") val senhaHash: String = ""
)

@Serializable
data class SubjectJson(
    val disciplina: String = "",
    val bimestre: Int = 1,
    val textos: List<LessonUnitJson> = emptyList()
)

@Serializable
data class LessonUnitJson(
    val id: String = "",
    val titulo: String = "",
    val conteudo: String = "",
    val perguntas: List<QuizQuestionJson> = emptyList(),
    val tarefa: TaskPromptJson? = null
)

@Serializable
data class QuizQuestionJson(
    val pergunta: String = "",
    val opcoes: List<String> = emptyList(),
    val correta: Int = 0
)

@Serializable
data class TaskPromptJson(
    val enunciado: String = "",
    @SerialName("palavra_chave") val palavraChave: String = ""
)

@Immutable
data class SubjectContent(
    val slug: String,
    val nome: String,
    val bimestre: Int,
    val isProvisional: Boolean,
    val unidades: List<LessonUnit>
)

@Immutable
data class LessonUnit(
    val id: String,
    val titulo: String,
    val conteudo: String,
    val perguntas: List<QuizQuestion>,
    val tarefa: TaskPrompt
)

@Immutable
data class QuizQuestion(
    val pergunta: String,
    val opcoes: List<String>,
    val correta: Int
)

@Immutable
data class TaskPrompt(
    val enunciado: String,
    val palavraChave: String
)

enum class FlagKind {
    NONE,
    UK,
    SPAIN
}

@Immutable
data class SubjectDescriptor(
    val slug: String,
    val nome: String,
    val emoji: String,
    val flag: FlagKind = FlagKind.NONE
)

@Immutable
data class SchoolMeeting(
    val titulo: String,
    val data: String,
    val horario: String,
    val tipo: String
)

@Immutable
data class HolidayDefinition(
    val nome: String,
    val data: String,
    val observacao: String
)

enum class HolidayTiming {
    PASSED,
    TODAY,
    NEXT_UPCOMING,
    UPCOMING
}

@Immutable
data class HolidayDisplayItem(
    val nome: String,
    val data: String,
    val observacao: String,
    val timing: HolidayTiming,
    val diffDays: Long
)

enum class NoticeCategory(val label: String) {
    AVISO("Aviso"),
    TAREFA("Tarefa"),
    AVALIACAO("Avaliação"),
    FALTAS("Faltas")
}

@Immutable
data class NoticeItem(
    val id: String,
    val titulo: String,
    val texto: String,
    val tipo: String,
    val data: String,
    val autor: String,
    val destino: String,
    val imagemPath: String? = null,
    val imageUrl: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Immutable
data class LoggedUser(
    val nome: String,
    val turma: String,
    val email: String = "",
    val isAdmin: Boolean = false
)

enum class AppDestination {
    INICIO,
    ESTUDOS,
    MENSAGENS,
    ADMIN
}

@Immutable
data class StudentBimesterOverview(
    val nome: String,
    val turma: String,
    val bimestersStarted: List<Boolean>
)

@Immutable
data class StudentTaskSubmission(
    val disciplinaNome: String,
    val unitId: String,
    val resposta: String
)

object PortalConstants {
    val ALUNOS: List<String> = listOf(
        "Aicha", "Ana", "Bianca", "Bruna", "Breno",
        "Davi", "Emerson", "Emilly", "Ester", "Evellen",
        "Gabriel", "Jamym", "J. Miguel", "J. Tiago", "L. Miguel",
        "Marcos", "M. Eloisa", "Nicollas", "Pedro", "Tomas",
        "Walber", "Willyamis"
    )

    const val ADMIN_HASH_SHA256 =
        "d3ff391289ea085d29dbd3670969ac6398f8e91351d9c2c592d2976a85d0c531"

    const val TESTER_NAME = "Tester"
    const val TESTER_HASH_SHA256 =
        "a665a45920422f9d417e4867efdc4fb8a04a1f3fff1fa07e998e86f7f7a27ae3"

    val DISCIPLINAS: List<SubjectDescriptor> = listOf(
        SubjectDescriptor("portugues", "Língua Portuguesa", "📖"),
        SubjectDescriptor("matematica", "Matemática", "📐"),
        SubjectDescriptor("ciencias", "Ciências", "🔬"),
        SubjectDescriptor("historia", "História", "🏛️"),
        SubjectDescriptor("geografia", "Geografia", "🌍"),
        SubjectDescriptor("ingles", "Inglês", "", FlagKind.UK),
        SubjectDescriptor("espanhol", "Espanhol", "", FlagKind.SPAIN),
        SubjectDescriptor("fisica", "Física", "⚛️"),
        SubjectDescriptor("musica", "Música", "🎵"),
        SubjectDescriptor("historia_cultura", "História da Cultura", "🎭"),
        SubjectDescriptor("artes", "Artes", "🎨")
    )

    val REUNIOES_ESCOLARES: List<SchoolMeeting> = listOf(
        SchoolMeeting("Reunião Geral da Escola", "15/09/2026", "18:30", "geral"),
        SchoolMeeting("Reunião de Turma - 6º D", "22/09/2026", "16:15", "turma"),
        SchoolMeeting("Conselho de Classe do 3º Bimestre", "29/09/2026", "17:00", "geral"),
        SchoolMeeting("Reunião de Pais e Mestres", "30/09/2026", "18:00", "pais")
    )

    val FERIADOS_VITORIA_PE: List<HolidayDefinition> = listOf(
        HolidayDefinition("Ano Novo", "01/01/2026", "Feriado Nacional"),
        HolidayDefinition("Santo Antão", "17/01/2026", "Padroeiro de Vitória de Santo Antão"),
        HolidayDefinition("Carnaval", "16/02/2026", "Ponto Facultativo Tradicional"),
        HolidayDefinition("Data Magna de Pernambuco", "06/03/2026", "Feriado Estadual e Emancipação de Vitória de Santo Antão"),
        HolidayDefinition("Sexta-feira Santa", "03/04/2026", "Feriado Nacional"),
        HolidayDefinition("Tiradentes", "21/04/2026", "Feriado Nacional"),
        HolidayDefinition("Dia do Trabalho", "01/05/2026", "Feriado Nacional"),
        HolidayDefinition("Corpus Christi", "04/06/2026", "Celebração Municipal"),
        HolidayDefinition("São João", "24/06/2026", "Festa Tradicional Nordestina"),
        HolidayDefinition("Independência do Brasil", "07/09/2026", "Feriado Nacional"),
        HolidayDefinition("Nossa Senhora Aparecida", "12/10/2026", "Feriado Nacional e Dia das Crianças"),
        HolidayDefinition("Finados", "02/11/2026", "Feriado Nacional"),
        HolidayDefinition("Proclamação da República", "15/11/2026", "Feriado Nacional"),
        HolidayDefinition("Dia da Consciência Negra", "20/11/2026", "Feriado Nacional"),
        HolidayDefinition("Natal", "25/12/2026", "Feriado Nacional")
    )
}
