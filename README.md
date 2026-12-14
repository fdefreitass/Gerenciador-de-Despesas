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
