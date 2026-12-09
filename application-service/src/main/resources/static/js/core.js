export const KEYWORDS = [['COFFEE', 'Coffee', 'coffee'], ['TEA', 'Tea', 'tea'], ['BAKED_GOODS', 'Baked Goods', 'croissant'], ['WHEELCHAIR_ACCESSIBLE', 'Wheelchair Accessible', 'accessible'], ['DOG_FRIENDLY', 'Dog Friendly', 'paw'], ['WIFI', 'Wi-Fi', 'wifi'], ['INDOOR_SEATING', 'Indoor Seating', 'chair'], ['OUTDOOR_SEATING', 'Outdoor Seating', 'tree']];
export const validRadius = n => Number.isFinite(n) && n >= 1 && n <= 50;
export const validLocation = p => p && Number.isFinite(p.latitude) && Number.isFinite(p.longitude) && Math.abs(p.latitude) <= 90 && Math.abs(p.longitude) <= 180;
export const wrapLongitude = n => ((n + 180) % 360 + 360) % 360 - 180;
export function visibleBounds(b) { const w = b.getWest(), e = b.getEast(); return { north: Math.min(90, b.getNorth()), south: Math.max(-90, b.getSouth()), west: e - w >= 360 ? -180 : wrapLongitude(w), east: e - w >= 360 ? 180 : wrapLongitude(e) }; }
// Haversine at equal latitude, then Web Mercator's linear longitude scale.
export function radiusZoom(lat, radius, width) { const phi = Math.max(-85.05112878, Math.min(85.05112878, lat)) * Math.PI / 180; const delta = 2 * Math.asin(Math.min(1, Math.sin(radius / (2 * 3958.7613)) / Math.cos(phi))); return Math.max(0, Math.min(19, Math.log2(Math.max(1, width) / (256 * delta / Math.PI)))); }
export class ApiError extends Error {
    constructor(status, body) { super(body?.message || `Request failed (${status}).`); this.status = status; this.code = body?.code; this.fieldErrors = body?.fieldErrors || {}; }
}
export function cookie(name) { const raw = document.cookie.split(';').map(x => x.trim()).find(x => x.startsWith(name + '=')); return raw ? decodeURIComponent(raw.slice(name.length + 1)) : ''; }
export async function request(url, { method = 'GET', body, account = false, signal, external = false } = {}) { const headers = { Accept: 'application/json' }; if (body !== undefined)
    headers['Content-Type'] = 'application/json'; if (account)
    headers['X-XSRF-TOKEN'] = cookie('XSRF-TOKEN'); const response = await fetch(url, { method, headers, body: body === undefined ? undefined : JSON.stringify(body), signal, cache: 'no-store', credentials: external ? 'omit' : 'same-origin' }); if (response.status === 204)
    return null; const data = await response.json().catch(() => null); if (!response.ok)
    throw new ApiError(response.status, data); if (data === null)
    throw new Error('Invalid server response.'); return data; }
const delay = ms => new Promise(r => setTimeout(r, ms));
// Only pending-search 404s are retryable. The deadline covers body reading too.
export async function pollResults(url, { timeout = 10000, interval = 1000, read = request, now = () => performance.now(), sleep = delay } = {}) { const end = now() + timeout; while (now() < end) {
    await sleep(Math.min(interval, Math.max(0, end - now())));
    const remaining = end - now();
    if (remaining <= 0)
        break;
    const abort = new AbortController(), timer = setTimeout(() => abort.abort(), remaining);
    try {
        const data = await read(url, { external: true, signal: abort.signal });
        if (now() > end)
            break;
        if (!Array.isArray(data))
            throw new Error('Invalid search results.');
        return data;
    }
    catch (e) {
        if (abort.signal.aborted)
            break;
        if (!(e.status === 404 && e.code === 'SEARCH_NOT_FOUND'))
            throw e;
    }
    finally {
        clearTimeout(timer);
    }
} throw new Error('Results are unavailable after 10 seconds. Please retry the search.'); }
