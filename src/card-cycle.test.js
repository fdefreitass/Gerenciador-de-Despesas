import test from 'node:test';import assert from 'node:assert/strict';import {cardDue} from './card-cycle.js';
test('closing day and year boundary',()=>{assert.equal(cardDue('2026-12-19',20,5),'2027-01-05');assert.equal(cardDue('2026-12-20',20,5),'2027-02-05')});
test('short month restores nominal due day',()=>{assert.equal(cardDue('2026-02-19',20,31),'2026-02-28');assert.equal(cardDue('2026-02-19',20,31,1),'2026-03-31');assert.equal(cardDue('2028-02-19',20,31),'2028-02-29')});
test('invalid input',()=>{assert.equal(cardDue('2026-02-30',20,31),null);assert.equal(cardDue('2026-02-19',null,31),null)});
