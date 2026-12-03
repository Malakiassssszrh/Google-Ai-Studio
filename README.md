# Portal de Estudos · 6º Ano D (Android)

Aplicativo Android nativo em Kotlin e Jetpack Compose para o Portal de Estudos da turma 6º Ano D (Bela Vista · Vitória de Santo Antão).

## Recursos Portados

- **Autenticação e Sessão**: Login de alunos (22 estudantes matriculados com seleção rápida e verificação SHA-256) e acesso administrativo com bloqueio progressivo após falhas e sessão persistida por 12 horas.
- **Início & Mural**: Boas-vindas, mural de comunicados com publicação e anexo de imagens (para Administrador e Walber), agenda escolar 2026 e calendário de feriados avaliado em tempo real no fuso horário de Brasília (`America/Sao_Paulo`).
- **Central de Notificações**: Contagem dinâmica de recados não lidos, marcação automática ao visualizar e opção de marcar todos como lidos.
- **Bimestres e Disciplinas**: 11 disciplinas com progresso global por bimestre, desbloqueio progressivo dos bimestres 2–4 ao concluir 100% do anterior e conteúdo didático completo com fallback curricular.
- **Sala de Estudo Interativa**: Ajuste de tamanho da fonte (`A-`, `A`, `A+`), leitura em voz alta nativa (`TextToSpeech` em `pt-BR`), questionários de fixação, caderno de tarefas com salvamento automático no banco Room e conclusão de unidades.
- **Perfil e Gestão**: Troca de foto de perfil via Android Photo Picker e Painel de Gestão administrativo com busca de alunos, visualização de respostas enviadas e exportação de relatório em CSV.
