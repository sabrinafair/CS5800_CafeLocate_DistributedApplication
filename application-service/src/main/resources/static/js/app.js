import { KEYWORDS, validRadius, validLocation, request, pollResults } from './core.js';
import { cityAutocomplete, cityLabel } from './autocomplete.js';
import { icon, fillIcons } from './icons.js';
import { loadLeaflet, makeMap, fitRadius, mapCriteria, cafeMarker, coords, point } from './maps.js';
const $ = (s, root = document) => root.querySelector(s), main = $('#main');
const meta = n => $(`meta[name="${n}"]`).content, discovery = meta('discovery-origin').replace(/\/$/, '');
const geoCredit = '<p class="data-credit">Place data powered by <a href="https://www.geoapify.com/" target="_blank" rel="noopener">Geoapify</a> · <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noopener">© OpenStreetMap contributors</a></p>';
const storageKey = 'cafelocate.current-search';
const defaults = () => ({ location: null, locationLabel: 'Choose location', radiusMiles: 20, keywords: [], sortOrder: 'NEAREST', mode: 'radius', searchId: null, mobileView: 'list', mapView: null });
function loadState() { try {
    const s = JSON.parse(sessionStorage.getItem(storageKey));
    return { ...defaults(), ...s };
}
catch {
    return defaults();
} }
let state = loadState(), username = meta('session-username'), results = [], busy = false, homeMap = null, mapLayer = null, mapMoved = false, mapProgrammatic = false, homeL = null, mapStarting = false, mapFailed = false;
const save = () => { try {
    sessionStorage.setItem(storageKey, JSON.stringify(state));
}
catch { /* browser storage unavailable */ } };
const go = path => location.assign(path), homePath = () => state.mobileView === 'map' ? '/map.html' : '/index.html';
const resultsUrl = (id, sort) => `${discovery}/api/searches/${encodeURIComponent(id)}${sort ? '?sort=' + encodeURIComponent(sort) : ''}`;
const detailUrl = id => `/cafe-details.html?searchId=${encodeURIComponent(state.searchId)}&cafeId=${encodeURIComponent(id)}`;
const element = (tag, cls, text) => { const n = document.createElement(tag); if (cls)
    n.className = cls; if (text !== undefined)
    n.textContent = text; return n; };
const notice = (message = '', error = false, target = $('#notice')) => { if (!target)
    return; target.textContent = message; target.classList.toggle('error', error); };
const message = e => e.code === 'SEARCH_NOT_FOUND' ? 'Search results are no longer available. Please search again.' : e.code === 'CAFE_NOT_FOUND' ? 'Cafe details are no longer available. Please search again.' : e instanceof TypeError ? 'Cannot reach the service. Check that both local services are running.' : e.message;
const pills = keys => { const row = element('div', 'pills'); KEYWORDS.forEach(([k, label]) => { if (keys?.includes(k))
    row.append(element('span', 'pill', label)); }); return row; };
const placeLabel = p => `${p.latitude.toFixed(4)}, ${p.longitude.toFixed(4)}`;
const locationButton = () => `<button type="button" class="location-control" id="choose-location">${icon('pin')}<span class="label"></span>${icon('down')}</button>`;
const back = (text = 'Back to results') => `<a class="back-link" href="${homePath()}">${icon('back')} ${text}</a>`;
fillIcons();
// The page, not local storage, supplies the authenticated principal. Refresh on account interaction.
const accountToggle = $('#account-toggle'), accountMenu = $('#account-menu');
function closeMenu(focus = false) { accountMenu.hidden = true; accountToggle.setAttribute('aria-expanded', 'false'); if (focus)
    accountToggle.focus(); }
function drawMenu() { accountMenu.innerHTML = `<div class="menu-heading"><span id="account-heading"></span><button class="icon-button" id="close-menu" aria-label="Close account menu">${icon('close')}</button></div><hr class="divider">${username ? `<button class="menu-item logout" id="logout">${icon('logout')} Log out</button>` : `<a class="menu-item" href="/login.html">${icon('login')} Log in <span class="end">${icon('right')}</span></a><hr class="divider"><a class="menu-item" href="/register.html">${icon('userplus')} Create an account <span class="end">${icon('right')}</span></a>`}<p class="field-error" id="menu-error" role="alert"></p>`; $('#account-heading').textContent = username ? `Hello, ${username}!` : 'Account'; $('#close-menu').onclick = () => closeMenu(true); if (username)
    $('#logout').onclick = logout; }
async function refreshSession() { const r = await fetch(location.pathname, { credentials: 'same-origin', cache: 'no-store', headers: { Accept: 'text/html' } }); if (!r.ok)
    throw new Error('Could not verify account session.'); const page = new DOMParser().parseFromString(await r.text(), 'text/html'); const marker = page.querySelector('meta[name="session-username"]'); if (!marker)
    throw new Error('Could not verify account session.'); username = marker.content; }
accountToggle.onclick = async () => { if (!accountMenu.hidden) {
    closeMenu();
    return;
} accountMenu.innerHTML = '<p class="muted" role="status">Checking account…</p>'; accountMenu.hidden = false; accountToggle.setAttribute('aria-expanded', 'true'); try {
    await refreshSession();
    if (!accountMenu.hidden)
        drawMenu();
}
catch (e) {
    if (!accountMenu.hidden) {
        accountMenu.replaceChildren(element('p', 'field-error', message(e)));
    }
} };
document.addEventListener('click', e => { if (!e.target.closest('.account-anchor'))
    closeMenu(); });
document.addEventListener('keydown', e => { if (e.key === 'Escape' && !accountMenu.hidden)
    closeMenu(true); });
window.addEventListener('pageshow', e => { if (e.persisted) {
    closeMenu();
    location.reload();
} });
async function logout() { const button = $('#logout'); button.disabled = true; try {
    await refreshSession();
    await request('/api/accounts/logout', { method: 'POST', account: true });
    username = '';
    go('/index.html');
}
catch (e) {
    $('#menu-error').textContent = message(e);
    button.disabled = false;
} }
// Search transaction: only replace active criteria and UUID after completed results arrive.
async function submitSearch(path, criteria, next, { onComplete, onBusy } = {}) { if (busy)
    return; busy = true; onBusy?.(true); notice('Retrieving cafes…'); try {
    const accepted = await request(path, { method: 'POST', body: criteria });
    if (!accepted.searchId)
        throw new Error('Search ID was not returned.');
    notice('Search accepted. Waiting for results…');
    const found = await pollResults(resultsUrl(accepted.searchId));
    state = { ...state, ...next, searchId: accepted.searchId };
    save();
    results = found;
    notice();
    onComplete?.(found);
}
catch (e) {
    notice(message(e), true);
}
finally {
    busy = false;
    onBusy?.(false);
} }
// Location selection is draft state until confirmed. City selection never submits a cafe search.
let picker = null, pickerL = null, pickerMarker = null, pickerSelection = null, pickerCallback = null, pickerToken = 0, pickerLabel = '', pickerKind = 'manual', locationRevision = 0;
const dialog = $('#location-dialog'), confirm = $('#confirm-location'), cityInput = $('#city-input'), suggestions = $('#city-suggestions');
const autocomplete = cityAutocomplete({ onResults: cities => {
    suggestions.replaceChildren(); suggestions.hidden = !cities.length;
    for (const city of cities) {
        const li = element('li'), button = element('button', null, cityLabel(city));
        button.type = 'button'; button.onclick = () => {
            autocomplete.cancel(); cityInput.value = cityLabel(city);
            selectPicker(city.location, cityLabel(city), 'city'); confirm.focus();
        }; li.append(button); suggestions.append(li);
    }
}, onStatus: text => $('#city-status').textContent = text });
cityInput.oninput = () => { locationRevision++; confirm.disabled = Boolean(cityInput.value.trim()) || !pickerSelection; autocomplete.input(cityInput.value); };
cityInput.onkeydown = e => { if (e.key === 'Enter' || e.key === 'ArrowDown') { const first = suggestions.querySelector('button'); if (first) { e.preventDefault(); first.focus(); } } };
function selectPicker(p, label, kind) {
    locationRevision++; pickerSelection = p; pickerLabel = label; pickerKind = kind; confirm.disabled = false;
    $('#picker-status').textContent = label;
    if (picker) {
        if (pickerMarker) pickerMarker.setLatLng(coords(p)); else pickerMarker = pickerL.marker(coords(p)).addTo(picker);
        if (kind !== 'manual') picker.setView(coords(p), 11);
    }
}
function closePicker() { if (dialog.open) dialog.close(); }
$('#close-location').onclick = closePicker;
$('#cancel-location').onclick = closePicker;
dialog.addEventListener('close', () => { pickerToken++; locationRevision++; autocomplete.cancel(); if (picker) picker.remove(); picker = null; pickerL = null; pickerMarker = null; pickerSelection = null; pickerCallback = null; });
confirm.onclick = () => { if (!pickerSelection) return; const chosen = pickerSelection, label = pickerLabel, kind = pickerKind, callback = pickerCallback; closePicker(); callback?.(chosen, label, kind); };
$('#picker-current').onclick = () => {
    autocomplete.cancel(); cityInput.value = ''; const revision = ++locationRevision, token = pickerToken;
    if (!navigator.geolocation) { $('#picker-status').textContent = 'Current location unavailable. Select a city or point on the map.'; return; }
    $('#picker-status').textContent = 'Finding your current location…';
    navigator.geolocation.getCurrentPosition(p => {
        if (dialog.open && token === pickerToken && revision === locationRevision)
            selectPicker({latitude:p.coords.latitude, longitude:p.coords.longitude}, 'Current location', 'current');
    }, () => { if (dialog.open && token === pickerToken && revision === locationRevision) $('#picker-status').textContent = 'Current location unavailable. Select a city or point on the map.'; }, {timeout:8000, maximumAge:0});
};
async function openPicker(initial, callback, initialLabel = null) {
    if (dialog.open) return;
    locationRevision++; const token = ++pickerToken; pickerCallback = callback; pickerSelection = validLocation(initial) ? initial : null;
    pickerLabel = pickerSelection ? initialLabel || placeLabel(pickerSelection) : ''; pickerKind = 'manual';
    autocomplete.cancel(); cityInput.value = ''; confirm.disabled = !pickerSelection;
    $('#picker-status').textContent = pickerLabel || 'Loading map…'; dialog.showModal(); cityInput.focus();
    try {
        const L = await loadLeaflet(); if (token !== pickerToken || !dialog.open) return;
        pickerL = L; picker = makeMap(L, $('#picker-map'), () => { $('#picker-status').textContent = 'Map tiles unavailable; check your connection. You can still use city suggestions.'; });
        picker.setView(pickerSelection ? coords(pickerSelection) : [20, 0], pickerSelection ? 11 : 2);
        if (pickerSelection) pickerMarker = L.marker(coords(pickerSelection)).addTo(picker);
        picker.on('click', e => { autocomplete.cancel(); cityInput.value = ''; const p = point(e.latlng); selectPicker(p, placeLabel(p), 'manual'); });
        picker.invalidateSize(); $('#picker-status').textContent = pickerLabel || 'Select a point on the map.';
    } catch (e) { if (token === pickerToken) $('#picker-status').textContent = 'Map unavailable. You can still choose a city or current location.'; }
}
// A city picked from the home toolbar becomes a transient criteria draft; old results stay intact.
// URL carries only selected city label/coordinates (no credentials); Cancel discards it.
function chooseHomeLocation(p, label, kind) {
    if (kind === 'city') {
        const query = new URLSearchParams({city:label, lat:String(p.latitude), lon:String(p.longitude)});
        go('/search.html?' + query); return;
    }
    locationSearch(p, label, !state.searchId && !validLocation(state.location));
}
function setHomeBusy(value) { ['#choose-location', '#filter', '#sort', '#area-search'].forEach(s => { const n = $(s); if (n)
    n.disabled = value || (s === '#area-search' && !homeMap); }); }
function locationSearch(p, label, nearby = false) {
    if (!validLocation(p) || busy) return;
    const next = { location: p, locationLabel: label, mode: 'radius', mapView: null };
    const criteria = nearby ? p : { location: p, radiusMiles: state.radiusMiles, keywords: state.keywords, sortOrder: state.sortOrder };
    if (nearby) Object.assign(next, { radiusMiles: 20, keywords: [], sortOrder: 'NEAREST' });
    // With no previous results, retain the selected location for a possible retry.
    if (!state.searchId) {
        state = { ...state, ...next }; save(); renderHomeResults(); syncMap(true);
    }
    submitSearch(nearby ? '/api/cafes/nearby' : '/api/cafes/search', criteria, next, {
        onComplete: () => { mapMoved = false; renderHomeResults(); syncMap(true); }, onBusy: setHomeBusy
    });
}
function setupHome() {
    if (location.pathname === '/map.html')
        state.mobileView = 'map';
    main.innerHTML = `<div class="toolbar">${locationButton()}<button id="filter" class="icon-button filter-button" aria-label="Search criteria">${icon('filter')}</button></div><div class="mobile-tabs"><button id="show-list">${icon('list')} Cafe List</button><button id="show-map">${icon('map')} Map</button></div><p class="notice" id="notice" role="status" aria-live="polite"></p><div class="workspace" id="workspace"><section class="map-panel" aria-label="Cafe map"><div id="home-map" class="map"></div><button id="area-search" class="primary map-search-button" disabled>Search This Area</button><p class="map-message" id="map-message" hidden></p></section><section class="list-panel" aria-label="Cafe list"><div class="list-heading"><h1 class="eyebrow">Caf&eacute; List</h1><select id="sort" class="sort" aria-label="Sort cafes"><option value="NEAREST">Nearest</option><option value="ALPHABETICAL">Alphabetical A–Z</option></select></div><hr class="divider"><p class="result-count" id="result-count"></p><div class="cafe-list" id="cafe-list" aria-live="polite"></div>${meta('cafe-provider') === 'geoapify' ? geoCredit : ''}</section></div>`;
    $('#choose-location').onclick = () => openPicker(state.location, chooseHomeLocation, state.locationLabel);
    $('#filter').onclick = () => { if (homeMap)
        rememberMap(); go('/search.html'); };
    $('#show-list').onclick = () => switchTab('list');
    $('#show-map').onclick = () => switchTab('map');
    $('#sort').onchange = sortResults;
    $('#area-search').onclick = () => { if (!homeMap)
        return; const criteria = mapCriteria(homeMap); const next = { ...criteria, mode: 'bounds', locationLabel: placeLabel(criteria.location), mapView: { center: criteria.location, zoom: homeMap.getZoom(), manual: true }, mobileView: state.mobileView }; submitSearch('/api/cafes/map-search', { ...criteria, keywords: state.keywords, sortOrder: state.sortOrder }, next, { onComplete: () => { mapMoved = true; renderHomeResults(); syncMap(false); }, onBusy: setHomeBusy }); };
    switchTab(state.mobileView);
    renderHomeResults();
    if (state.searchId) {
        $('#result-count').textContent = '';
        $('#cafe-list').replaceChildren();
        setHomeBusy(true);
        busy = true;
        notice('Loading cached results…');
        request(resultsUrl(state.searchId, state.sortOrder), { external: true }).then(found => { results = found; renderHomeResults(); syncMap(false); notice(); }).catch(e => { notice(message(e), true); if (e.status === 404) {
            state.searchId = null;
            save();
            renderHomeResults();
        } }).finally(() => { busy = false; setHomeBusy(false); $('#area-search').disabled = !homeMap; });
    }
    else if (!validLocation(state.location)) {
        notice('Finding your current location…');
        if (!navigator.geolocation) {
            notice('Location is unavailable. Select a location on the map.', true);
            openPicker(null, chooseHomeLocation);
            return;
        }
        const initialRevision = locationRevision;
        navigator.geolocation.getCurrentPosition(p => { if (!state.searchId && !busy && !dialog.open && initialRevision === locationRevision)
            locationSearch({ latitude: p.coords.latitude, longitude: p.coords.longitude }, 'Current location', true); }, () => { if (!state.searchId && !busy && initialRevision === locationRevision) {
            notice('Current location unavailable. Select a location on the map.', true);
            openPicker(null, chooseHomeLocation);
        } }, { timeout: 8000, maximumAge: 0 });
    }
    else {
        notice('Choose a location or open search criteria to search again.');
    }
}
function switchTab(view) { state.mobileView = view; save(); $('#workspace').dataset.mobileView = view; $('#show-list').setAttribute('aria-pressed', String(view === 'list')); $('#show-map').setAttribute('aria-pressed', String(view === 'map')); ensureHomeMap(); }
function renderHomeResults() { $('#choose-location .label').textContent = state.locationLabel; $('#sort').value = state.sortOrder; $('#result-count').textContent = state.searchId ? `${results.length} ${results.length === 1 ? 'café' : 'cafés'} ${state.mode === 'bounds' ? 'in this area' : `within ${state.radiusMiles} miles`}` : ''; const list = $('#cafe-list'); list.replaceChildren(); if (!results.length) {
    list.append(element('p', 'muted', state.searchId ? 'No cafes match your search criteria.' : 'Choose a location to find nearby cafes.'));
    return;
} for (const r of results) {
    const a = element('a', 'cafe-card');
    a.href = detailUrl(r.cafe.id);
    a.dataset.cafeId = r.cafe.id;
    const d = element('div', 'distance', r.distanceMiles.toFixed(1));
    d.append(element('small', null, 'mi'));
    const content = element('div', 'card-body');
    content.append(element('span', 'cafe-name', r.cafe.name), pills(r.cafe.keywords));
    a.append(d, content);
    a.insertAdjacentHTML('beforeend', icon('right'));
    list.append(a);
} }
async function sortResults() { if (!state.searchId || busy) {
    $('#sort').value = state.sortOrder;
    return;
} const sort = $('#sort').value; setHomeBusy(true); busy = true; try {
    results = await request(resultsUrl(state.searchId, sort), { external: true });
    state.sortOrder = sort;
    save();
    renderHomeResults();
    notice();
}
catch (e) {
    $('#sort').value = state.sortOrder;
    notice(message(e), true);
}
finally {
    busy = false;
    setHomeBusy(false);
    $('#area-search').disabled = !homeMap;
} }
function rememberMap() { if (!homeMap)
    return; state.mapView = { center: point(homeMap.getCenter()), zoom: homeMap.getZoom(), manual: mapMoved }; save(); }
function mapError(text) { const m = $('#map-message'); if (m) {
    m.textContent = text;
    m.hidden = false;
} }
async function ensureHomeMap() { const node = $('#home-map'); if (!node || node.clientWidth === 0 || mapStarting || mapFailed)
    return; if (homeMap) {
    syncMap(false);
    return;
} mapStarting = true; try {
    homeL = await loadLeaflet();
    if (node.clientWidth === 0)
        return;
    homeMap = makeMap(homeL, node, () => mapError('Map tiles unavailable. Check your connection.'));
    if (meta('cafe-provider') === 'geoapify') homeMap.attributionControl.addAttribution('Powered by <a href="https://www.geoapify.com/">Geoapify</a>');
    mapLayer = homeL.layerGroup().addTo(homeMap);
    mapProgrammatic = true;
    const saved = state.mapView;
    mapMoved = Boolean(saved?.manual || state.mode === 'bounds');
    if (saved?.manual && validLocation(saved.center))
        homeMap.setView(coords(saved.center), saved.zoom);
    else if (validLocation(state.location))
        fitRadius(homeMap, state.location, state.radiusMiles);
    else
        homeMap.setView([20, 0], 2);
    mapProgrammatic = false;
    homeMap.on('dragstart zoomstart', () => { if (!mapProgrammatic)
        mapMoved = true; });
    homeMap.on('moveend', () => { if (!mapProgrammatic)
        rememberMap(); });
    syncMap(false);
    $('#area-search').disabled = busy;
    new ResizeObserver(() => { if (node.clientWidth > 0)
        syncMap(false); }).observe(node);
}
catch (e) {
    mapFailed = true;
    mapError(message(e));
}
finally {
    mapStarting = false;
} }
function syncMap(reset) { if (!homeMap || $('#home-map').clientWidth === 0)
    return; mapProgrammatic = true; homeMap.invalidateSize({ pan: false, animate: false }); if (reset)
    mapMoved = false; if (!mapMoved && state.mode === 'radius' && validLocation(state.location))
    fitRadius(homeMap, state.location, state.radiusMiles); mapLayer.clearLayers(); if (validLocation(state.location))
    homeL.circleMarker(coords(state.location), { radius: 6, color: 'white', weight: 2, fillColor: '#C34F60', fillOpacity: 1 }).addTo(mapLayer); for (const r of results) {
    const m = cafeMarker(homeL, mapLayer, r.cafe);
    const popup = element('div', 'popup-content');
    const a = element('a', null, r.cafe.name);
    a.href = detailUrl(r.cafe.id);
    popup.append(a, pills(r.cafe.keywords));
    popup.addEventListener('click', e => { if (!e.target.closest('a'))
        go(a.href); });
    m.bindPopup(popup);
    m.on('popupopen', () => { document.querySelectorAll('.cafe-card').forEach(c => c.classList.toggle('selected', c.dataset.cafeId === r.cafe.id)); });
    m.on('popupclose', () => document.querySelectorAll('.cafe-card.selected').forEach(c => c.classList.remove('selected')));
} mapProgrammatic = false; rememberMap(); }
window.addEventListener('resize', () => { if ($('#home-map'))
    ensureHomeMap(); });
function setupCriteria() {
    let draft = { location: state.location, locationLabel: state.locationLabel, radiusMiles: state.radiusMiles, keywords: [...state.keywords], sortOrder: state.sortOrder };
    const params = new URLSearchParams(location.search);
    if (params.get('city') && params.get('lat')?.trim() && params.get('lon')?.trim()) {
        const p = {latitude:Number(params.get('lat')), longitude:Number(params.get('lon'))};
        if (validLocation(p)) { draft.location = p; draft.locationLabel = params.get('city').slice(0,360); }
    }
    main.innerHTML = `<form class="narrow" id="criteria-form" novalidate><h1 class="eyebrow">Search Criteria</h1><hr class="divider"><p class="notice" id="notice" role="status"></p><section class="section"><h2 class="section-label">Location</h2>${locationButton()}<p class="muted">Choose a city, current location or a point on the map.</p></section><section class="section"><h2 class="section-label">Search radius</h2><div class="radius-panel"><div class="radius-row">${icon('pin')}<label for="radius-number">Distance from location</label><input type="number" id="radius-number" min="1" max="50" step="any" required><span>mi</span></div><input type="range" class="range" id="radius-slider" min="1" max="50" step="any" aria-label="Search radius in miles"><div class="range-labels muted"><span>1 mi</span><span>50 mi</span></div></div><p class="muted" id="radius-help"></p></section><hr class="divider"><section class="section"><div class="section-heading"><h2 class="section-label">Keywords</h2><span class="muted" id="selected-count"></span></div><div class="keyword-grid" id="keyword-grid"></div><p class="muted" id="keyword-help"></p></section><hr class="divider"><div class="actions"><a class="text-button" href="${homePath()}">Cancel</a><button class="primary" id="submit-criteria">${icon('search')} Search</button></div></form>`;
    const n = $('#radius-number'), s = $('#radius-slider');
    n.value = s.value = draft.radiusMiles;
    function radiusUI() { s.style.setProperty('--fill', `${(Number(s.value) - 1) / 49 * 100}%`); $('#radius-help').textContent = validRadius(n.valueAsNumber) ? `Search within ${n.value} miles of your selected location.` : 'Enter a radius between 1 and 50 miles.'; }
    n.oninput = () => { if (validRadius(n.valueAsNumber))
        s.value = n.value; radiusUI(); };
    s.oninput = () => { n.value = Number(s.value).toFixed(1).replace(/\.0$/, ''); s.value = n.value; radiusUI(); };
    radiusUI();
    function refreshDraft() { $('#choose-location .label').textContent = draft.locationLabel; $('#selected-count').textContent = `${draft.keywords.length} selected`; $('#keyword-help').textContent = draft.keywords.length ? 'Results must match all selected keywords.' : 'No keywords selected. All eligible cafes and bakeries may be returned.'; $('#keyword-grid').querySelectorAll('button').forEach(b => b.setAttribute('aria-pressed', String(draft.keywords.includes(b.dataset.key)))); }
    for (const [key, label, symbol] of KEYWORDS) {
        const b = element('button', 'keyword-choice');
        b.type = 'button';
        b.dataset.key = key;
        b.innerHTML = icon(symbol);
        b.append(element('span', null, label));
        b.onclick = () => { draft.keywords = draft.keywords.includes(key) ? draft.keywords.filter(k => k !== key) : [...draft.keywords, key]; refreshDraft(); };
        $('#keyword-grid').append(b);
    }
    refreshDraft();
    $('#choose-location').onclick = () => openPicker(draft.location, (p, label) => { draft.location = p; draft.locationLabel = label; refreshDraft(); }, draft.locationLabel);
    $('#criteria-form').onsubmit = e => { e.preventDefault(); if (!validLocation(draft.location)) {
        notice('Choose a search location.', true);
        return;
    } if (!validRadius(n.valueAsNumber)) {
        notice('Enter a radius between 1 and 50 miles.', true);
        n.focus();
        return;
    } draft.radiusMiles = n.valueAsNumber; const body = { location: draft.location, radiusMiles: draft.radiusMiles, keywords: draft.keywords, sortOrder: draft.sortOrder }; submitSearch('/api/cafes/search', body, { ...draft, mode: 'radius', mapView: null }, { onComplete: () => go(homePath()), onBusy: v => $('#criteria-form').querySelectorAll('button,input').forEach(el => el.disabled = v) }); };
}
async function setupDetails() { main.innerHTML = `<div class="narrow">${back()}<p class="notice" id="notice" role="status">Loading café details…</p><div id="detail-content" class="narrow"></div></div>`; const params = new URLSearchParams(location.search), searchId = params.get('searchId'), id = params.get('cafeId'); if (!searchId || !id) {
    notice('Select a cafe from the results first.', true);
    return;
} try {
    const r = await request(`${discovery}/api/searches/${encodeURIComponent(searchId)}/cafes/${encodeURIComponent(id)}`, { external: true });
    const c = r.cafe;
    const content = $('#detail-content'), head = element('div', 'detail-header');
    head.append(element('p', 'eyebrow muted', 'Café details'), element('h1', null, c.name));
    const dist = element('div', 'detail-distance');
    dist.innerHTML = icon('pin');
    dist.append(document.createTextNode(`${r.distanceMiles.toFixed(1)} miles away`));
    head.append(dist, pills(c.keywords));
    content.append(head);
    for (const [symbol, label, value] of [['clock', 'Opening hours', c.openingHours], ['pin', 'Address', c.address], ['phone', 'Phone number', c.phoneNumber]]) {
        content.append(element('hr', 'divider'));
        const row = element('div', 'detail-row'), i = element('div', 'detail-icon'), v = element('div', 'detail-value');
        i.innerHTML = icon(symbol);
        v.append(element('h2', 'section-label', label));
        const text = element('p', null, value || 'Not available');
        if (!value) {
            text.style.fontStyle = 'italic';
        }
        if (symbol === 'pin' && value) {
            const a = element('a', 'maps-link', value);
            a.href = `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(`${c.location.latitude},${c.location.longitude}`)}`;
            a.target = '_blank';
            a.rel = 'noopener noreferrer';
            v.append(a);
        }
        else
            v.append(text);
        if (symbol === 'pin' && validLocation(c.location)) {
            const a = element('a', 'maps-link', 'Open in Maps');
            a.href = `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(`${c.location.latitude},${c.location.longitude}`)}`;
            a.target = '_blank';
            a.rel = 'noopener noreferrer';
            v.append(a);
        }
        row.append(i, v);
        content.append(row);
    }
    if (meta('cafe-provider') === 'geoapify') content.insertAdjacentHTML('beforeend', geoCredit);
    notice();
}
catch (e) {
    notice(message(e), true);
} }
function setupAccount(register) {
    const fields = register ? [['firstName', 'First name', 'text', 'given-name', ''], ['lastName', 'Last name', 'text', 'family-name', ''], ['email', 'Email', 'email', 'email', 'mail'], ['username', 'Username', 'text', 'username', 'account'], ['password', 'Password', 'password', 'new-password', 'lock']] : [['identifier', 'Email or username', 'text', 'username', 'mail'], ['password', 'Password', 'password', 'current-password', 'lock']];
    main.innerHTML = `${back('Back to cafés')}<form id="account-form" class="account-card" novalidate><div class="account-heading"><div class="account-avatar">${icon(register ? 'userplus' : 'account')}</div><h1>${register ? 'Create an account' : 'Welcome back'}</h1><p class="muted">${register ? 'Join CaféLocaté today.' : 'Log in to your CaféLocaté account.'}</p></div><p class="notice" id="notice" role="alert"></p>${fields.map(([name, label, type, auto, symbol]) => `<div class="form-field"><label for="${name}">${label}${register ? ' <span class="required">*</span>' : ''}</label><div class="field-input">${symbol ? icon(symbol) : ''}<input id="${name}" name="${name}" type="${type}" autocomplete="${auto}" placeholder="${label}" required aria-describedby="${name}-error"></div><p class="field-error" id="${name}-error"></p>${register && name === 'password' ? '<p class="muted">Minimum 8 characters; maximum 72 UTF-8 bytes.</p>' : ''}</div>`).join('')}<button class="primary" id="account-submit">${register ? 'Create account' : 'Log in'}</button><div class="form-footer">${register ? 'Already have an account?' : "Don't have an account?"}<a href="${register ? '/login.html' : '/register.html'}">${register ? 'Log in' : 'Create an account'}</a></div></form>`;
    const form = $('#account-form');
    const fieldError = (name, error) => { const f = form.elements.namedItem(name), p = document.getElementById(`${name}-error`); if (f && p) {
        f.setAttribute('aria-invalid', 'true');
        p.textContent = error;
    } };
    if (!register) {
        const email = new URLSearchParams(location.search).get('existing');
        if (email === '1')
            notice('An account already exists. Please log in.');
    }
    form.onsubmit = async (e) => { e.preventDefault(); if (busy)
        return; for (const [name] of fields) {
        form.elements[name].removeAttribute('aria-invalid');
        $(`#${name}-error`).textContent = '';
    } notice(); const data = Object.fromEntries(new FormData(form)); let missing = false; for (const [name] of fields)
        if (!data[name]?.trim()) {
            fieldError(name, 'This field is required.');
            missing = true;
        } if (missing)
        return; busy = true; $('#account-submit').disabled = true; try {
        await refreshSession();
        await request(register ? '/api/accounts' : '/api/accounts/login', { method: 'POST', body: data, account: true });
        go('/index.html');
    }
    catch (e) {
        if (e.code === 'ACCOUNT_ALREADY_EXISTS') {
            go('/login.html?existing=1');
            return;
        }
        notice(message(e), true);
        Object.entries(e.fieldErrors || {}).forEach(([k, v]) => fieldError(k, v));
    }
    finally {
        busy = false;
        $('#account-submit').disabled = false;
    } };
}
switch (location.pathname) {
    case '/search.html':
        setupCriteria();
        break;
    case '/cafe-details.html':
        setupDetails();
        break;
    case '/login.html':
        setupAccount(false);
        break;
    case '/register.html':
        setupAccount(true);
        break;
    default: setupHome();
}
