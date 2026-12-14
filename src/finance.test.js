import test from 'node:test';import assert from 'node:assert/strict';import {parseCents,monthBounds,totals} from './finance.js';
test('centavos exatos',()=>{assert.equal(parseCents('50,90'),5090);assert.equal(parseCents('0,01'),1);assert.throws(()=>parseCents('0'));assert.throws(()=>parseCents('1,001'));});
test('virada do ano',()=>assert.deepEqual(monthBounds('2026-12'),['2026-12-01','2027-01-01']));
test('totais',()=>assert.deepEqual(totals([{kind:'expense',amount_cents:100},{kind:'income',amount_cents:250}]),{income:250,expense:100}));

import {breakdown,cashSummary} from './finance.js';
test('categorias agrupam apenas despesas',()=>assert.deepEqual(breakdown([{kind:'expense',category:'A',amount_cents:200},{kind:'expense',category:'A',amount_cents:50},{kind:'income',category:'A',amount_cents:500}]),[{category:'A',cents:250}]));
test('realizado e previsto nao se confundem',()=>assert.deepEqual(cashSummary([{kind:'income',status:'settled',amount_cents:1000},{kind:'expense',status:'planned',amount_cents:300}]),{all:{income:1000,expense:300},settled:{income:1000,expense:0},projected:700,realized:1000}));
