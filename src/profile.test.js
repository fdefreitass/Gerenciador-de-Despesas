import test from 'node:test';import assert from 'node:assert/strict';import {initials,greeting} from './profile.js';
test('name, initials and empty fallback',()=>{assert.equal(initials('  Ana Silva  '),'AS');assert.equal(initials(''),'MA');assert.equal(greeting(' Ana Silva '),'Olá, Ana!');assert.equal(greeting(''),'Olá, boas-vindas.')});
