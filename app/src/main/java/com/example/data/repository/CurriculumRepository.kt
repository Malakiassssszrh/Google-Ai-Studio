package com.example.data.repository

import android.content.Context
import com.example.model.LessonUnit
import com.example.model.PortalConstants
import com.example.model.QuizQuestion
import com.example.model.StudentProfileJson
import com.example.model.SubjectContent
import com.example.model.SubjectJson
import com.example.model.TaskPrompt
import com.example.util.PortalUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

class CurriculumRepository(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val bimesterCache = mutableMapOf<Pair<Int, String>, SubjectContent>()

    suspend fun loadStudentProfile(name: String): StudentProfileJson? = withContext(Dispatchers.IO) {
        val slug = PortalUtils.studentSlug(name)
        runCatching {
            val raw = context.assets.open("dados/alunos/$slug.json")
                .bufferedReader(Charsets.UTF_8)
                .use { it.readText() }
            val parsed = json.decodeFromString<StudentProfileJson>(raw)
            parsed.copy(
                nome = PortalUtils.fixMojibake(parsed.nome),
                turma = PortalUtils.fixMojibake(parsed.turma),
                escola = PortalUtils.fixMojibake(parsed.escola)
            )
        }.getOrNull()
    }

    suspend fun loadBimesterSubjects(bimester: Int): Map<String, SubjectContent> =
        withContext(Dispatchers.IO) {
            val result = linkedMapOf<String, SubjectContent>()
            for (disc in PortalConstants.DISCIPLINAS) {
                result[disc.slug] = loadSubjectContent(disc.slug, bimester)
            }
            result
        }

    suspend fun loadSubjectContent(subjectSlug: String, bimester: Int): SubjectContent =
        withContext(Dispatchers.IO) {
            bimesterCache[bimester to subjectSlug]?.let { return@withContext it }

            val discName = PortalConstants.DISCIPLINAS.find { it.slug == subjectSlug }?.nome ?: subjectSlug
            val assetPath = "dados/bimestres/bimestre$bimester/$subjectSlug.json"

            val loaded: SubjectContent = runCatching {
                val raw = context.assets.open(assetPath)
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
                val parsed = json.decodeFromString<SubjectJson>(raw)
                if (parsed.textos.isNotEmpty()) {
                    complementSubjectContent(parsed, subjectSlug, discName, bimester, isProvisional = false)
                } else {
                    buildFallbackSubjectContent(subjectSlug, discName, bimester)
                }
            }.getOrElse {
                buildFallbackSubjectContent(subjectSlug, discName, bimester)
            }

            bimesterCache[bimester to subjectSlug] = loaded
            loaded
        }

    private fun complementSubjectContent(
        parsed: SubjectJson,
        subjectSlug: String,
        discName: String,
        bimester: Int,
        isProvisional: Boolean
    ): SubjectContent {
        val units = parsed.textos.mapIndexed { idx, rawUnit ->
            val title = PortalUtils.fixMojibake(rawUnit.titulo.ifBlank { "Unidade ${idx + 1}" })
            val body = PortalUtils.fixMojibake(rawUnit.conteudo)

            val questions = if (rawUnit.perguntas.isNotEmpty()) {
                rawUnit.perguntas.map { q ->
                    QuizQuestion(
                        pergunta = PortalUtils.fixMojibake(q.pergunta),
                        opcoes = q.opcoes.map { PortalUtils.fixMojibake(it) },
                        correta = q.correta
                    )
                }
            } else {
                listOf(
                    QuizQuestion(
                        pergunta = "Qual é o tema principal estudado nesta unidade de $discName?",
                        opcoes = listOf(
                            title,
                            "Um assunto sem relação com a disciplina",
                            "Apenas a data de hoje",
                            "Não há tema para estudar"
                        ),
                        correta = 0
                    ),
                    QuizQuestion(
                        pergunta = "Qual atitude ajuda a compreender melhor o conteúdo?",
                        opcoes = listOf(
                            "Ler com atenção, resumir e explicar com suas palavras",
                            "Pular a leitura e marcar qualquer resposta",
                            "Estudar somente pelo título",
                            "Desistir ao encontrar uma dúvida"
                        ),
                        correta = 0
                    ),
                    QuizQuestion(
                        pergunta = "Como você pode relacionar esta aprendizagem ao cotidiano?",
                        opcoes = listOf(
                            "Buscando um exemplo real e justificando a relação",
                            "Ignorando situações reais",
                            "Copiando sem compreender",
                            "Não fazendo nenhuma reflexão"
                        ),
                        correta = 0
                    )
                )
            }

            val task = if (rawUnit.tarefa != null && rawUnit.tarefa.enunciado.isNotBlank()) {
                TaskPrompt(
                    enunciado = PortalUtils.fixMojibake(rawUnit.tarefa.enunciado),
                    palavraChave = PortalUtils.fixMojibake(rawUnit.tarefa.palavraChave)
                )
            } else {
                TaskPrompt(
                    enunciado = "Atividade provisória para revisão docente: em 4 a 6 linhas, explique o que você aprendeu sobre “$title” em $discName e dê um exemplo do cotidiano.",
                    palavraChave = "revisão"
                )
            }

            LessonUnit(
                id = rawUnit.id.ifBlank { "${subjectSlug}_${bimester}_${idx + 1}" },
                titulo = title,
                conteudo = body,
                perguntas = questions,
                tarefa = task
            )
        }

        return SubjectContent(
            slug = subjectSlug,
            nome = PortalUtils.fixMojibake(parsed.disciplina.ifBlank { discName }),
            bimestre = bimester,
            isProvisional = isProvisional,
            unidades = units
        )
    }

    private fun buildFallbackSubjectContent(
        subjectSlug: String,
        discName: String,
        bimester: Int
    ): SubjectContent {
        val baseTopics = when (bimester) {
            1 -> listOf("Fundamentos e Conceitos Iniciais", "Exploração Prática", "Aplicações no Cotidiano", "Revisão Temática e Desafios")
            2 -> listOf("Aprofundamento Teórico", "Métodos e Investigação", "Relações Interdisciplinares", "Síntese do Bimestre")
            3 -> listOf("Estruturas e Modelos", "Fenômenos e Análise Crítica", "Tecnologia e Sociedade", "Avaliação e Consolidação")
            else -> listOf("Tópicos Avançados do 6º Ano", "Projetos e Soluções Práticas", "Cidadania e Meio Ambiente", "Revisão Geral e Transição")
        }

        val units = baseTopics.mapIndexed { idx, topic ->
            val unitId = "${subjectSlug}_${bimester}_${idx + 1}"
            LessonUnit(
                id = unitId,
                titulo = "$topic - $discName",
                conteudo = """
                    UNIDADE ${idx + 1}: ${topic.uppercase()}

                    Bem-vindo ao estudo de $discName no ${bimester}º Bimestre do 6º Ano!

                    1. CONCEITO PRINCIPAL
                    Nesta lição, investigamos os princípios fundamentais de $discName. O aprendizado escolar se torna significativo quando conectamos o conhecimento dos livros com o nosso cotidiano em sociedade.

                    2. COMO APLICAR NO DIA A DIA
                    Observe atentamente como os conceitos de $discName estão presentes na sua rotina, na sua escola, na sua cidade e no planeta. Refletir criticamente sobre o que aprendemos nos torna protagonistas do nosso próprio futuro.

                    3. DICAS DE ESTUDO ATIVO
                    - Leia o conteúdo com calma e destaque os termos principais.
                    - Formule perguntas com suas próprias palavras.
                    - Pratique respondendo ao questionário e completando o desafio do caderno de tarefas logo abaixo!
                """.trimIndent(),
                perguntas = listOf(
                    QuizQuestion(
                        pergunta = "Qual é o objetivo central ao estudar $topic em $discName?",
                        opcoes = listOf(
                            "Compreender o conceito e saber aplicá-lo em situações práticas",
                            "Apenas memorizar palavras sem entender o significado",
                            "Ignorar as explicações e pular para outra matéria",
                            "Não há utilidade prática neste conhecimento"
                        ),
                        correta = 0
                    ),
                    QuizQuestion(
                        pergunta = "Qual método ajuda você a fixar melhor o que estudou nesta unidade?",
                        opcoes = listOf(
                            "Apenas ler o título da lição uma única vez",
                            "Resumir o assunto, explicar com suas palavras e responder às atividades",
                            "Deixar para estudar tudo no último dia sem fazer anotações",
                            "Desistir na primeira dúvida que surgir"
                        ),
                        correta = 1
                    )
                ),
                tarefa = TaskPrompt(
                    enunciado = "✏️ CADERNO DE TAREFAS: Escreva um pequeno texto de 4 a 6 linhas explicando o que você achou mais interessante sobre $topic em $discName e cite um exemplo real de como isso se relaciona com a sua vida.",
                    palavraChave = "estou lendo"
                )
            )
        }

        return SubjectContent(
            slug = subjectSlug,
            nome = discName,
            bimestre = bimester,
            isProvisional = true,
            unidades = units
        )
    }
}
