# Android nativo — Alpha 0.4
Kotlin, Jetpack Compose, Android 8+ (API 26). Compartilha o projeto Supabase da web, sem WebView. Login com conta confirmada na web, consulta por mês, resultado previsto/realizado, cadastro, edição, exclusão e vínculo a meios de pagamento existentes. Cadastro e recuperação de senha abrem a web; agora há cadastro/arquivamento de meios de pagamento, análise por categoria, extrato com filtros e navegação inferior. O refresh token é criptografado com AES-GCM e Android Keystore; a senha e o token de acesso não são persistidos. Renovação ao reabrir e antes de chamadas autenticadas; atualização a cada 60s enquanto ativo e ocioso, e ao retornar. Em caso de sessão revogada, novo login. Logout limpa o token local; sem rede, a revogação remota não pode ser garantida. Offline, notificações, faturas e UI final ainda pendentes. Sem dados reais no alpha. Apenas chave publicável no APK; RLS do Supabase permanece obrigatória.

## APK
GitHub Actions > Android Alpha > execução > Artifacts. Baixar ZIP e extrair APK. Permitir instalação da fonte selecionada somente durante a instalação. O primeiro build usa assinatura debug do runner se ANDROID_TEST_KEYSTORE_B64 não estiver configurado; nesse caso atualizações futuras podem exigir desinstalar. Para assinatura de testes persistente, o proprietário deve guardar uma chave de teste (não produção) e configurar o secret ANDROID_TEST_KEYSTORE_B64 com um keystore debug compatível (alias androiddebugkey, senha android). Não versionar a chave nem compartilhar no chat. Versão comercial terá outro identificador e assinatura de produção sob controle do proprietário.
## Desenvolvimento
JDK 17, Gradle 8.11.1, Android SDK 35. No diretório android: gradle :app:testDebugUnitTest :app:assembleDebug. Build de homologação usa versionCode crescente do workflow. Não publicar na Play Store sem aprovação.

## Homologação 0.3
Testar login, fechar e reabrir, logout, retorno do plano de fundo, expiração da sessão, filtro, meios de pagamento, realização e análise. Validar sincronização web/mobile com dados fictícios. Resultado mensal não representa saldo bancário.

## Alpha 0.4
Compra parcelada divide valor total em 2 a 60 parcelas; recorrência repete o valor mensal em 2 a 60 meses. Todos os itens são previstos; baixa e edição são individuais. API gera série em transação única, com identificador para retry. A primeira data é a data de lançamento, não o fechamento/vencimento da fatura. Faturas, limites e transferência ainda pendentes. Testar sincronização, virada de mês e retry antes de dados reais.

## Alpha 0.5
Configuração de limite, fechamento e vencimento de cartões, fatura mensal estimada por data dos lançamentos e baixa integral dos itens previstos sem duplicar despesas. Datas do cartão são informativas; registrar o vencimento como data de cada parcela. Diferença entre limite cadastrado e total previsto não é saldo de crédito fornecido pelo banco. Pagamento parcial, histórico de baixas e ajustes de ciclo permanecem pendentes. Validar no dispositivo e usar somente dados fictícios.

## Alpha 0.6 — Projeção financeira
Horizontes de 3, 6 ou 12 meses a partir do mês selecionado. Receitas, despesas, resultado previsto, realizado e acumulado dos lançamentos cadastrados, incluindo meses sem registros. A projeção não inventa lançamentos futuros, não representa saldo bancário e não substitui conciliação. Função SQL documentada em docs/schema-v005.sql na develop. Validar no aparelho e usar apenas dados fictícios.

## Alpha 0.7 — Orçamentos e metas
Orçamento por categoria e mês, consumo previsto (incluindo realizados), valor realizado e alertas internos de 80% e acima de 100%. Metas com valor-alvo, prazo opcional, contribuições registradas e progresso. Contribuições não movimentam dinheiro nem alteram lançamentos; exclusão da meta remove seus registros de contribuição. Histórico detalhado e edição individual de contribuições ainda pendentes. Migração em docs/schema-v006.sql na develop. Validar com dados fictícios nas duas plataformas.

## Alpha 0.8 — Relatórios
Relatórios mensais e anuais, compromissos por categoria versus período anterior, comprometimento da renda e resultados previstos/realizados. Exportação resumida CSV e PDF gerados localmente via seletor de arquivos do Android. Sem envio de documentos a terceiros pelo app. Não é extrato detalhado ou evolução patrimonial. Migração docs/schema-v007.sql na develop. Testar exportação no aparelho.

## Alpha 0.9 — Central de alertas
Consulta automática ao entrar/atualizar, com 3, 7 ou 15 dias de antecedência, despesas previstas atrasadas e próximas, parcelas de cartão agrupadas por mês e cartão dentro da janela, alertas de orçamento a partir de 80% e projeção negativa nos próximos três meses incluindo o atual. Datas dos lançamentos são tratadas como vencimentos. Até 200 avisos prioritários por consulta, com contagem total. Os avisos são recalculados e desaparecem quando resolvidos; não há push, e-mail, histórico de leitura nem agendamento em segundo plano. Migração docs/schema-v008.sql na develop. Homologar no aparelho.

## Alpha 0.10 — Saldos e transferências
Saldo inicial de banco/dinheiro antes dos lançamentos da data-base, valor negativo/zero permitido, data-base fixa após salvar. Corrigir valor inicial recalcula histórico. Saldos por data incluem apenas lançamentos realizados vinculados e transferências internas, inclusive contas arquivadas. Transferências não integram receitas/despesas, e exigem duas contas ativas configuradas. Histórico mostra até 100 transferências. Não há consulta bancária, patrimônio líquido, débito bancário automático da fatura nem cálculo automático do ciclo do cartão; não usar para conciliação real. SQL em docs/schema-v009.sql e schema-v010.sql na develop. Testar no aparelho com dados fictícios.

## Alpha 0.11 — Redesign O Analista
Identidade provisória O Analista, paleta azul, tema claro/escuro salvo localmente, ícones vetoriais originais, dashboard com gráfico acumulado dos lançamentos, resumos reais de metas/orçamentos/cartões, ocultação de valores apenas na visão geral e navegação separada de relatórios e alertas. Sem mudanças no esquema ou nas regras financeiras. Verificar todas as telas e fluxos no aparelho, inclusive exportações e modo escuro. Pendências anteriores de conciliação de faturas, ciclos automáticos, patrimônio líquido e assinatura definitiva permanecem.
