import test from 'node:test';import assert from 'node:assert/strict';import {parseCents,monthBounds,totals} from './finance.js';
test('centavos exatos',()=>{assert.equal(parseCents('50,90'),5090);assert.equal(parseCents('0,01'),1);assert.throws(()=>parseCents('0'));assert.throws(()=>parseCents('1,001'));});
test('virada do ano',()=>assert.deepEqual(monthBounds('2026-12'),['2026-12-01','2027-01-01']));
test('totais',()=>assert.deepEqual(totals([{kind:'expense',amount_cents:100},{kind:'income',amount_cents:250}]),{income:250,expense:100}));
