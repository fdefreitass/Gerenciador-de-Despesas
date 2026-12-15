# V0.12.7 — Homologação técnica financeira

## Regressão de banco (2026-12-15)
- Executados com sucesso os scripts docs/test-v0122.sql a docs/test-v0127.sql no projeto de desenvolvimento, em transações revertidas.
- Cenário integrado: compra de R$ 200,01 em duas parcelas (R$ 100,01 e R$ 100,00), transferência interna de R$ 100,00, pagamento parcial de R$ 40,00, quitação de R$ 60,01 e cancelamento da última quitação. Saldo da conta A após pagamento parcial: R$ 860,00; conta B: R$ 300,00; fatura restante: R$ 60,01. Orçamento e relatório mantêm despesa de R$ 100,01; alerta mostra R$ 60,01. Meta não entra no patrimônio. Repetições idempotentes e isolamento verificados.
- 15 lançamentos pré-existentes preservados (R$ 5.250,00 de receitas e R$ 3.894,16 de despesas).
- RLS habilitado nas 15 tabelas públicas; SELECT/INSERT anônimos indisponíveis. Aviso preexistente: proteção de senhas vazadas desabilitada.

## Regras de negócio e limites
- Compras no ciclo automático permanecem previstas até serem integralmente cobertas; não é permitido alterar diretamente sua situação, tipo, cartão ou data original da compra. Vencimento pode ser ajustado se não houver pagamento vinculado e não anteceder a compra. O pagamento parcial reduz saldo da conta e valor aberto da fatura; relatório realizado reconhece a compra somente quando integralmente coberta, no mês de vencimento. Relatório não é extrato bancário.
- Cancelamento corrige o lançamento original, não solicita estorno real. Quitações legadas/manuais não ganham vínculo retroativo.
- Ciclos por dias corridos, sem feriados/horários de corte; compra no fechamento entra no próximo ciclo. Modo manual preservado.
- Categorias principais preservam a agregação histórica; subcategorias são opcionais; relatórios ainda agrupam por categoria principal.
- Patrimônio estimado a partir de valores cadastrados e posições diárias sob demanda. Não há cotação, avaliação automática ou Open Finance.
- Contribuições de metas não movimentam contas.

## Aceite manual antes de liberar a versão
1. Instalar APK da branch feat/android-alpha e abrir web de desenvolvimento com conta de teste.
2. Criar duas contas com saldo-base e cartão configurado. Criar compra automática parcelada e verificar a mesma série no extrato das duas plataformas.
3. Registrar transferência, pagar parte da fatura, quitar restante, cancelar registro, conferir saldos, fatura, relatórios, projeções, orçamentos e alertas.
4. Criar categoria/subcategoria, meta, editar e excluir contribuição, editar valor patrimonial e registrar posição.
5. Testar sessão, erros de rede, atualização, temas, layout responsivo e exportação PDF/CSV, sem usar dados reais.
6. Confirmar deploy web, assinatura do APK, recuperação de conta e revisão de segurança antes do beta.

Compilações devem ser verificadas no GitHub Actions. Testes SQL não substituem testes de interface/dispositivo. Main permanece intocada. Nenhum serviço pago contratado.
