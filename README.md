# Gerenciador de Despesas — Alpha 0.2
Produto independente, nome comercial em definição. Aplicativo web React/Vite e futuro Android nativo Kotlin/Compose, compartilhando Supabase. Sem IA ou serviços pagos no MVP.
## Web
Node 22 LTS. Execute npm install, copie .env.example para .env.local, configure URL e chave publicável do Supabase, npm run dev. Build: npm run build. Testes: npm test.
## Cloudflare Pages
Branch de preview: develop. Produção: main apenas depois da homologação. Build npm run build, saída dist, raiz do repositório. Configure VITE_SUPABASE_URL e VITE_SUPABASE_PUBLISHABLE_KEY no ambiente de build. Em Supabase Auth, configure Site URL e redirect URLs exatas da hospedagem. Mantenha confirmação de e-mail habilitada; valide cadastro, recuperação, login e isolamento antes de aceitar dados reais. Nunca utilize service_role no cliente.
## Estado
Alpha: receitas/despesas, categorias simples, mês, saldo do mês, edição/exclusão. Contas e cartões como meios de pagamento, arquivamento, situação previsto/realizado, filtro e busca, e despesas por categoria. O resultado realizado é fluxo mensal, não saldo bancário. Faturas, limites, parcelas, transferências, recorrências, Android e branding definitivo ainda pendentes. Política de dados e testes E2E pendentes. Banco utiliza centavos inteiros e RLS por titular. Nenhum dado bancário real necessário para teste.
## Banco
docs/schema-v001.sql é a referência da migração inicial. docs/schema-v002.sql adiciona meios de pagamento e situação; docs/security-v001.sql registra ajuste de segurança. Não reaplique em banco já migrado. Não misture com SCC Produção.

## Alpha 0.6 — Projeção financeira
Horizontes de 3, 6 ou 12 meses a partir do mês selecionado. Receitas, despesas, resultado previsto, realizado e acumulado dos lançamentos cadastrados, incluindo meses sem registros. A projeção não inventa lançamentos futuros, não representa saldo bancário e não substitui conciliação. Função SQL documentada em docs/schema-v005.sql na develop. Validar no aparelho e usar apenas dados fictícios.

## Alpha 0.7 — Orçamentos e metas
Orçamento por categoria e mês, consumo previsto (incluindo realizados), valor realizado e alertas internos de 80% e acima de 100%. Metas com valor-alvo, prazo opcional, contribuições registradas e progresso. Contribuições não movimentam dinheiro nem alteram lançamentos; exclusão da meta remove seus registros de contribuição. Histórico detalhado e edição individual de contribuições ainda pendentes. Migração em docs/schema-v006.sql na develop. Validar com dados fictícios nas duas plataformas.

## Alpha 0.11 — Redesign O Analista
Identidade provisória, composição premium azul, navegação desktop e mobile, visão geral com dados reais, gráfico acumulado, atalhos de cadastro, filtros de extrato e tema claro/escuro. O controle de ocultação se aplica somente à visão geral. As regras financeiras existentes e o banco permanecem inalterados. A versão deve ser homologada no navegador e no dispositivo antes do uso comercial.
