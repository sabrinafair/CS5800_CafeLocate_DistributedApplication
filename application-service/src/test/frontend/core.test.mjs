// Optional dependency-free checks; no Node dependency is required to build/run the Java application.
import assert from 'node:assert/strict';
import {validRadius,validLocation,visibleBounds,radiusZoom,ApiError,pollResults} from '../../main/resources/static/js/core.js';
assert.equal(validRadius(1),true);assert.equal(validRadius(50),true);assert.equal(validRadius(0),false);assert.equal(validRadius(Infinity),false);assert.equal(validLocation({latitude:0,longitude:0}),true);assert.equal(validLocation({latitude:91,longitude:0}),false);
const bounds=(w,e)=>({getWest:()=>w,getEast:()=>e,getNorth:()=>40,getSouth:()=>20});
assert.deepEqual(visibleBounds(bounds(170,190)),{north:40,south:20,west:170,east:-170});assert.equal(visibleBounds(bounds(-200,200)).east,180);
assert.ok(Math.abs(radiusZoom(34,20,800)-radiusZoom(34,20,400)-1)<1e-9);assert.ok(radiusZoom(34,5,400)>radiusZoom(34,20,400));
// Verify that the longitude half-width implied by zoom measures 20 Haversine miles.
const z=radiusZoom(34,20,600), d=600/(256*2**z)*Math.PI;
assert.ok(Math.abs(2*3958.7613*Math.asin(Math.cos(34*Math.PI/180)*Math.sin(d/2))-20)<1e-8);
let time=0, attempts=0;const clock={now:()=>time,sleep:async ms=>{time+=ms;}};
assert.deepEqual(await pollResults('test',{...clock,read:async()=>{if(++attempts===1)throw new ApiError(404,{code:'SEARCH_NOT_FOUND'});return [];}}),[]);assert.equal(attempts,2);
time=0;await assert.rejects(pollResults('test',{...clock,read:async()=>{throw new ApiError(503,{code:'BROKER_UNAVAILABLE'});}}),e=>e.status===503);assert.equal(time,1000);
time=0;attempts=0;await assert.rejects(pollResults('test',{...clock,read:async()=>{attempts++;throw new ApiError(404,{code:'SEARCH_NOT_FOUND'});}}),/10 seconds/);assert.equal(time,10000);assert.equal(attempts,9);
console.log('Frontend core checks passed.');
