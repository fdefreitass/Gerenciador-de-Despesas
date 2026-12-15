import test from 'node:test';import assert from 'node:assert/strict';import {onboardingSeen,markOnboardingSeen,tourSteps} from './onboarding.js';
test('tour is independent by account',()=>{const m=new Map(),s={getItem:k=>m.get(k),setItem:(k,v)=>m.set(k,v)};assert.equal(onboardingSeen(s,'a'),false);assert.equal(markOnboardingSeen(s,'a'),true);assert.equal(onboardingSeen(s,'a'),true);assert.equal(onboardingSeen(s,'b'),false)});
test('storage denial is nonfatal',()=>{const s={getItem(){throw Error()},setItem(){throw Error()}};assert.equal(onboardingSeen(s,'a'),false);assert.equal(markOnboardingSeen(s,'a'),false)});
test('tour has four steps',()=>assert.equal(tourSteps.length,4));
