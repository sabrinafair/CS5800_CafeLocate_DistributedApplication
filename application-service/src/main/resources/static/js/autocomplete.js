import { request, validLocation } from './core.js';
export const cityLabel = c => [c.city, c.state, c.country].filter(Boolean).join(', ');
// Cancel delayed and in-flight work; generation guards against a late response even if abort is ignored.
export function cityAutocomplete({ read = request, wait = 400, onResults, onStatus, schedule = setTimeout, unschedule = clearTimeout }) {
    let timer, abort, generation = 0;
    function cancel() { generation++; unschedule(timer); abort?.abort(); abort = null; onResults([]); onStatus(''); }
    function input(value) {
        cancel(); const q = value.trim(), token = generation;
        if (q.length < 2 || q.length > 120) return;
        timer = schedule(async () => {
            if (token !== generation) return;
            const controller = new AbortController(); abort = controller; onStatus('Finding cities…');
            try {
                const cities = await read('/api/locations/autocomplete?q=' + encodeURIComponent(q), { signal: controller.signal });
                if (token !== generation) return;
                if (!Array.isArray(cities)) throw new Error('Invalid suggestions');
                const valid = cities.filter(c => c && typeof c.city === 'string' && typeof c.country === 'string' && validLocation(c.location)).slice(0,5);
                onResults(valid); onStatus(valid.length ? '' : 'No matching cities. Try another name or select a point on the map.');
            } catch (e) {
                if (token === generation && !controller.signal.aborted) onStatus('City suggestions unavailable. Use current location or select a point on the map.');
            } finally { if (token === generation) abort = null; }
        }, wait);
    }
    return { input, cancel };
}
