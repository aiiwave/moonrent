(() => {
  'use strict';

  const API = '/api/v1';
  const LEAFLET = '/webjars/leaflet/1.9.4/dist/';

  let accessToken = null;
  let me = null;
  let sessionEndsAt = 0;
  let locationsCache = null;

  const $ = (id) => document.getElementById(id);

  function carImg(src, alt, extra) {
    const remote = /^https:\/\//.test(src || '');
    const fallback = remote ? '/img/cars/placeholder.svg' : (src || '/img/cars/placeholder.svg');
    const first = remote ? src : fallback.replace(/\.svg$/, '.jpg');
    const attrs = Object.assign({ src: first, alt: alt || '' }, extra || {});
    attrs.onerror = (event) => {
      event.target.onerror = null;
      event.target.src = fallback;
    };
    return el('img', attrs);
  }

  function el(tag, attrs, ...children) {
    const node = document.createElement(tag);
    Object.entries(attrs || {}).forEach(([key, value]) => {
      if (value === null || value === undefined || value === false) return;
      if (key === 'class') node.className = value;
      else if (key === 'html') node.innerHTML = value;
      else if (key.startsWith('on') && typeof value === 'function') node.addEventListener(key.slice(2), value);
      else node.setAttribute(key, value === true ? '' : value);
    });
    children.flat().forEach((child) => {
      if (child === null || child === undefined || child === false) return;
      node.append(child.nodeType ? child : document.createTextNode(String(child)));
    });
    return node;
  }

  const ICONS = {
    pin: '<path d="M12 21s7-6.2 7-11a7 7 0 1 0-14 0c0 4.8 7 11 7 11z"/><circle cx="12" cy="10" r="2.5"/>',
    seat: '<path d="M7 4h4l1 7h5a2 2 0 0 1 2 2v3H9a2 2 0 0 1-2-2z"/><path d="M9 19h10"/>',
    gear: '<circle cx="12" cy="12" r="3"/><path d="M12 3v3M12 18v3M3 12h3M18 12h3M5.6 5.6l2.1 2.1M16.3 16.3l2.1 2.1M18.4 5.6l-2.1 2.1M7.7 16.3l-2.1 2.1"/>',
    fuel: '<path d="M5 20V5a1 1 0 0 1 1-1h7a1 1 0 0 1 1 1v15"/><path d="M4 20h11M14 9h2l3 3v6a1.5 1.5 0 0 1-3 0v-3"/><path d="M7 8h5"/>',
    calendar: '<rect x="4" y="5" width="16" height="15" rx="2"/><path d="M8 3v4M16 3v4M4 10h16"/>',
    check: '<path d="M5 12.5l4.5 4.5L19 7.5"/>',
    car: '<path d="M4 16v-4l2-5h12l2 5v4"/><path d="M4 12h16"/><circle cx="8" cy="16.5" r="1.8"/><circle cx="16" cy="16.5" r="1.8"/>',
    shield: '<path d="M12 3l7 3v5c0 4.5-3 8-7 10-4-2-7-5.5-7-10V6z"/><path d="M9 12l2 2 4-4"/>',
    clock: '<circle cx="12" cy="12" r="8"/><path d="M12 8v4l3 2"/>',
    tag: '<path d="M3 12V4h8l10 10-8 8z"/><circle cx="7.5" cy="8.5" r="1.3"/>',
    user: '<circle cx="12" cy="8" r="4"/><path d="M4 21a8 8 0 0 1 16 0"/>',
    arrow: '<path d="M5 12h14M13 6l6 6-6 6"/>',
    search: '<circle cx="11" cy="11" r="6.5"/><path d="M16 16l5 5"/>',
    plus: '<path d="M12 5v14M5 12h14"/>',
    x: '<path d="M6 6l12 12M18 6L6 18"/>'
  };

  function icon(name, size) {
    const s = size || 18;
    return el('span', {
      class: 'ico',
      html: '<svg viewBox="0 0 24 24" width="' + s + '" height="' + s +
        '" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">' +
        ICONS[name] + '</svg>'
    });
  }

  const money = (n) => new Intl.NumberFormat('en-US').format(Math.round(Number(n))) + ' \u20b8';

  function fmtDate(iso) {
    if (!iso) return '';
    const [y, m, d] = iso.split('-').map(Number);
    return new Date(y, m - 1, d).toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' });
  }

  function isoDate(date) {
    const m = String(date.getMonth() + 1).padStart(2, '0');
    const d = String(date.getDate()).padStart(2, '0');
    return date.getFullYear() + '-' + m + '-' + d;
  }

  const today = () => isoDate(new Date());

  function addDays(iso, n) {
    const [y, m, d] = iso.split('-').map(Number);
    return isoDate(new Date(y, m - 1, d + n));
  }

  const daysBetween = (a, b) => {
    const [y1, m1, d1] = a.split('-').map(Number);
    const [y2, m2, d2] = b.split('-').map(Number);
    return Math.round((Date.UTC(y2, m2 - 1, d2) - Date.UTC(y1, m1 - 1, d1)) / 86400000);
  };

  function correlationId() {
    if (window.crypto && crypto.randomUUID) return crypto.randomUUID();
    return 'web-' + Date.now() + '-' + Math.random().toString(16).slice(2);
  }

  let toastTimer = null;
  function toast(message, isError, ref) {
    const box = $('toast');
    box.replaceChildren(el('span', {}, message), ref ? el('small', {}, 'Ref: ' + ref) : null);
    box.className = 'show' + (isError ? ' err' : '');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => { box.className = ''; }, isError ? 6000 : 3800);
  }

  async function api(method, path, body) {
    const headers = { 'X-Correlation-Id': correlationId() };
    if (body !== undefined) headers['Content-Type'] = 'application/json';
    if (accessToken) headers.Authorization = 'Bearer ' + accessToken;
    let response;
    try {
      response = await fetch(path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
    } catch (e) {
      toast('Cannot reach the server. Check your connection.', true);
      return { status: 0, json: null };
    }
    const text = await response.text();
    let json = null;
    try { json = text ? JSON.parse(text) : null; } catch (e) { json = null; }
    if (response.status === 401 && accessToken) {
      signOut();
      toast('Your session ended. Please sign in again.', true, json && json.correlationId);
      go('/login');
    }
    return { status: response.status, json };
  }

  function explain(r) {
    const e = r.json || {};
    return e.message ? e.message : 'Something went wrong (' + r.status + ')';
  }

  function fail(r) {
    const e = r.json || {};
    toast(explain(r), true, e.correlationId);
  }

  const ok = (r) => r.status >= 200 && r.status < 300;

  function parseHash() {
    const raw = location.hash.replace(/^#/, '') || '/';
    const [path, query] = raw.split('?');
    const params = new URLSearchParams(query || '');
    return { path: path || '/', params };
  }

  function go(path) {
    if (location.hash === '#' + path) route();
    else location.hash = path;
  }

  const STATUS = {
    REQUESTED: ['Pending', 'pending'],
    APPROVED: ['Confirmed', 'ok'],
    RENTED: ['Picked up', 'info'],
    REJECTED: ['Declined', 'bad'],
    CANCELLED: ['Cancelled', 'muted']
  };

  function statusBadge(status) {
    const [label, tone] = STATUS[status] || [status, 'muted'];
    return el('span', { class: 'badge ' + tone }, label);
  }

  const ROLE_LABEL = { USER: 'Customer', MANAGER: 'Manager', ADMIN: 'Admin' };
  const roleBadge = (role) => el('span', { class: 'badge role-' + role }, ROLE_LABEL[role] || role);

  const CLASS_LABEL = { ECONOMY: 'Economy', COMFORT: 'Comfort', SUV: 'SUV', MINIVAN: 'Minivan', PREMIUM: 'Premium' };
  const TRANS_LABEL = { AUTOMATIC: 'Automatic', MANUAL: 'Manual' };
  const FUEL_LABEL = { PETROL: 'Petrol', DIESEL: 'Diesel', HYBRID: 'Hybrid', ELECTRIC: 'Electric' };

  function skeleton(count) {
    return el('div', { class: 'grid cars' }, Array.from({ length: count || 6 }, () =>
      el('div', { class: 'card car skeleton' }, el('div', { class: 'ph img' }), el('div', { class: 'ph line' }),
        el('div', { class: 'ph line short' }))));
  }

  function empty(title, text, action) {
    return el('div', { class: 'empty' },
      el('div', { class: 'empty-art' }, icon('car', 38)),
      el('h3', {}, title), el('p', {}, text), action || null);
  }

  async function getLocations() {
    if (locationsCache) return locationsCache;
    const r = await api('GET', API + '/locations');
    locationsCache = ok(r) ? r.json : [];
    return locationsCache;
  }

  const cityList = (locations) => [...new Set(locations.map((l) => l.city))];

  function loadLeaflet() {
    if (window.L) return Promise.resolve(window.L);
    return new Promise((resolve, reject) => {
      document.head.append(el('link', { rel: 'stylesheet', href: LEAFLET + 'leaflet.css' }));
      const script = el('script', { src: LEAFLET + 'leaflet.js' });
      script.onload = () => resolve(window.L);
      script.onerror = () => reject(new Error('map library did not load'));
      document.head.append(script);
    });
  }

  function mapTiles(L, map) {
    L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: 18,
      attribution: '&copy; OpenStreetMap contributors'
    }).addTo(map);
  }

  function carCard(car) {
    return el('a', { class: 'card car', href: '#/cars/' + car.id },
      el('div', { class: 'img-wrap' },
        carImg(car.photo, car.name, { loading: 'lazy' }),
        el('span', { class: 'tag' }, CLASS_LABEL[car.carClass] || car.carClass)),
      el('div', { class: 'body' },
        el('h3', {}, car.name),
        el('div', { class: 'sub' }, icon('pin', 15), car.location + ', ' + car.city),
        el('ul', { class: 'specs' },
          el('li', {}, icon('gear', 15), TRANS_LABEL[car.transmission]),
          el('li', {}, icon('fuel', 15), FUEL_LABEL[car.fuel]),
          el('li', {}, icon('seat', 15), car.seats + ' seats')),
        el('div', { class: 'price-row' },
          el('div', {}, el('b', {}, money(car.pricePerDay)), el('span', { class: 'per' }, ' / day')),
          el('span', { class: 'go' }, 'View', icon('arrow', 16)))));
  }

  function render(...nodes) {
    $('view').replaceChildren(...nodes);
    window.scrollTo(0, 0);
  }

  function renderNav() {
    const path = parseHash().path;
    const links = [['/', 'Home'], ['/cars', 'Cars'], ['/map', 'Pickup points']];
    if (me && me.role === 'USER') links.push(['/bookings', 'My bookings']);
    if (me && me.role === 'MANAGER') links.push(['/staff', 'Manage']);
    if (me && me.role === 'ADMIN') links.push(['/staff', 'Dashboard']);
    $('nav').replaceChildren(...links.map(([to, label]) => el('a', {
      href: '#' + to,
      class: (to === '/' ? path === '/' : path.startsWith(to)) ? 'active' : ''
    }, label)));

    const account = $('account');
    if (!me) {
      account.replaceChildren(
        el('a', { class: 'btn ghost', href: '#/login' }, 'Sign in'),
        el('a', { class: 'btn primary', href: '#/register' }, 'Join'));
      return;
    }
    const initials = me.fullName.split(/\s+/).map((p) => p[0]).slice(0, 2).join('').toUpperCase();
    const menu = el('div', { class: 'menu', hidden: true },
      el('div', { class: 'menu-head' }, el('b', {}, me.fullName), el('small', {}, '@' + me.username), roleBadge(me.role)),
      el('a', { href: '#/profile' }, icon('user', 16), 'Profile'),
      me.role === 'USER' ? el('a', { href: '#/bookings' }, icon('calendar', 16), 'My bookings') : null,
      el('button', { type: 'button', onclick: () => { signOut(); toast('Signed out'); go('/'); } }, icon('x', 16), 'Sign out'));
    const toggle = el('button', {
      type: 'button', class: 'avatar', 'aria-label': 'Account menu',
      onclick: (e) => { e.stopPropagation(); menu.hidden = !menu.hidden; }
    }, initials);
    account.replaceChildren(el('div', { class: 'account-wrap' }, toggle, menu));
  }

  function signOut() {
    accessToken = null;
    me = null;
    sessionEndsAt = 0;
    renderNav();
  }

  function requireLogin() {
    if (me) return true;
    const next = location.hash.replace(/^#/, '');
    go('/login?next=' + encodeURIComponent(next));
    return false;
  }

  function requireRole(...roles) {
    if (!requireLogin()) return false;
    if (!roles.includes(me.role)) {
      render(empty('Not available', 'Your account does not have access to this page.',
        el('a', { class: 'btn primary', href: '#/' }, 'Back to home')));
      return false;
    }
    return true;
  }

  const routes = [];
  const on = (pattern, handler) => routes.push([new RegExp('^' + pattern + '$'), handler]);

  async function route() {
    renderNav();
    $('nav').classList.remove('open');
    $('burger').setAttribute('aria-expanded', 'false');
    const { path, params } = parseHash();
    for (const [re, handler] of routes) {
      const match = path.match(re);
      if (match) {
        await handler(match.slice(1), params);
        return;
      }
    }
    render(empty('Page not found', 'The page you are looking for does not exist.',
      el('a', { class: 'btn primary', href: '#/' }, 'Back to home')));
  }

  on('/', async () => {
    const hero = el('section', { class: 'hero' },
      el('div', { class: 'hero-inner' },
        el('p', { class: 'eyebrow' }, 'Almaty \u00b7 Astana \u00b7 Shymkent'),
        el('h1', {}, 'Rent a car under the Kazakh sky'),
        el('p', { class: 'lead' }, 'Pick a car, choose your dates and book in minutes. Clear prices, free cancellation before pickup.'),
        el('div', { id: 'search-slot' })),
      el('div', { class: 'hero-moon', 'aria-hidden': 'true' }));
    const body = el('div', { id: 'home-body' }, skeleton(3));
    render(hero, body);

    const [locations, carsResponse] = await Promise.all([getLocations(), api('GET', API + '/cars?sort=newest')]);
    const cars = ok(carsResponse) ? carsResponse.json : [];

    const city = el('select', { id: 'q-city', 'aria-label': 'City' },
      el('option', { value: '' }, 'All cities'), cityList(locations).map((c) => el('option', { value: c }, c)));
    const start = el('input', { type: 'date', id: 'q-start', min: today(), value: addDays(today(), 1) });
    const end = el('input', { type: 'date', id: 'q-end', min: addDays(today(), 2), value: addDays(today(), 4) });
    const type = el('select', { id: 'q-class', 'aria-label': 'Car type' },
      el('option', { value: '' }, 'Any type'),
      Object.entries(CLASS_LABEL).map(([v, l]) => el('option', { value: v }, l)));
    start.addEventListener('change', () => {
      end.min = addDays(start.value, 1);
      if (end.value <= start.value) end.value = addDays(start.value, 2);
    });
    const form = el('form', { class: 'search-card', onsubmit: (e) => {
      e.preventDefault();
      const q = new URLSearchParams();
      if (city.value) q.set('city', city.value);
      if (type.value) q.set('carClass', type.value);
      q.set('start', start.value);
      q.set('end', end.value);
      go('/cars?' + q.toString());
    } },
      el('label', {}, 'City', city), el('label', {}, 'Pick-up', start), el('label', {}, 'Return', end),
      el('label', {}, 'Car type', type),
      el('button', { class: 'btn primary lg', type: 'submit' }, icon('search', 18), 'Search cars'));
    $('search-slot').replaceChildren(form);

    const stats = el('section', { class: 'stats-strip' },
      el('div', {}, el('b', {}, String(cars.length)), el('span', {}, 'cars in the fleet')),
      el('div', {}, el('b', {}, String(locations.length)), el('span', {}, 'pickup points')),
      el('div', {}, el('b', {}, String(cityList(locations).length)), el('span', {}, 'cities')),
      el('div', {}, el('b', {}, '5%\u201315%'), el('span', {}, 'off longer rentals')));

    const classTiles = Object.entries(CLASS_LABEL).map(([value, label]) => {
      const list = cars.filter((c) => c.carClass === value);
      if (!list.length) return null;
      const from = Math.min(...list.map((c) => Number(c.pricePerDay)));
      return el('a', { class: 'tile', href: '#/cars?carClass=' + value },
        carImg(list[0].photo, '', { loading: 'lazy' }),
        el('div', {}, el('b', {}, label), el('span', {}, 'from ' + money(from) + ' / day')));
    });

    const steps = el('div', { class: 'steps' },
      [['search', 'Choose', 'Filter by city, class and dates. Only cars that are free for your dates are shown.'],
       ['calendar', 'Book', 'See the exact price with discounts and extras, then send the request in one click.'],
       ['check', 'Drive', 'A manager confirms your booking. Pick up the keys at the point you selected.']]
        .map(([ic, title, text], i) => el('div', { class: 'step' },
          el('div', { class: 'step-ico' }, icon(ic, 22)), el('span', { class: 'step-n' }, String(i + 1)),
          el('h3', {}, title), el('p', {}, text))));

    const perks = el('div', { class: 'perks' },
      [['tag', 'Honest prices', 'The price you see is the price you pay. Longer rentals get up to 15% off.'],
       ['shield', 'Free cancellation', 'Cancel any time before the car is handed over.'],
       ['clock', 'Fast answers', 'Requests are reviewed by our managers during the day.']]
        .map(([ic, title, text]) => el('div', { class: 'perk' }, icon(ic, 22), el('div', {}, el('b', {}, title), el('p', {}, text)))));

    const pickup = el('div', { class: 'loc-list' }, locations.map((l) => el('a', { class: 'loc', href: '#/map' },
      icon('pin', 18), el('div', {}, el('b', {}, l.name), el('span', {}, l.address + ', ' + l.city)),
      el('em', {}, l.cars + ' cars'))));

    body.replaceChildren(
      stats,
      el('section', { class: 'section' }, el('div', { class: 'section-head' }, el('h2', {}, 'Choose your class'),
        el('a', { href: '#/cars' }, 'All cars')), el('div', { class: 'tiles' }, classTiles)),
      el('section', { class: 'section' }, el('div', { class: 'section-head' }, el('h2', {}, 'Newest in the fleet'),
        el('a', { href: '#/cars?sort=newest' }, 'See all')),
        el('div', { class: 'grid cars' }, cars.slice(0, 6).map(carCard))),
      el('section', { class: 'section' }, el('div', { class: 'section-head' }, el('h2', {}, 'How it works')), steps),
      el('section', { class: 'section alt' }, perks),
      el('section', { class: 'section' }, el('div', { class: 'section-head' }, el('h2', {}, 'Pickup points'),
        el('a', { href: '#/map' }, 'Open the map')), pickup));
  });

  on('/cars', async (_, params) => {
    const locations = await getLocations();
    const f = {
      city: params.get('city') || '', carClass: params.get('carClass') || '',
      transmission: params.get('transmission') || '', fuel: params.get('fuel') || '',
      minSeats: params.get('minSeats') || '', maxPrice: params.get('maxPrice') || '',
      start: params.get('start') || '', end: params.get('end') || '',
      sort: params.get('sort') || 'price_asc', loc: params.get('loc') || ''
    };
    const results = el('div', { class: 'results' });
    const count = el('div', { class: 'count' }, 'Loading\u2026');
    let timer = null;
    let ticket = 0;

    function query() {
      const q = new URLSearchParams();
      Object.entries(f).forEach(([k, v]) => { if (v && k !== 'loc') q.set(k, v); });
      return q;
    }

    async function load() {
      const mine = ++ticket;
      results.replaceChildren(skeleton(6));
      const shown = new URLSearchParams(query());
      if (f.loc) shown.set('loc', f.loc);
      history.replaceState(null, '', '#/cars' + (shown.toString() ? '?' + shown.toString() : ''));
      if ((f.start && !f.end) || (!f.start && f.end)) {
        count.textContent = 'Pick both dates to check availability';
        results.replaceChildren();
        return;
      }
      const r = await api('GET', API + '/cars?' + query().toString());
      if (mine !== ticket) return;
      if (!ok(r)) {
        count.textContent = '';
        results.replaceChildren(empty('Could not load cars', explain(r)));
        return;
      }
      let list = r.json;
      if (f.loc) list = list.filter((c) => c.location === f.loc);
      count.textContent = list.length + (list.length === 1 ? ' car found' : ' cars found') +
        (f.start && f.end ? ' for ' + fmtDate(f.start) + ' \u2013 ' + fmtDate(f.end) : '');
      results.replaceChildren(list.length
        ? el('div', { class: 'grid cars' }, list.map(carCard))
        : empty('No cars match', 'Try other dates, another city or fewer filters.',
          el('button', { class: 'btn primary', type: 'button', onclick: () => go('/cars') }, 'Reset filters')));
    }

    function changed() {
      clearTimeout(timer);
      timer = setTimeout(load, 220);
    }

    const select = (key, label, options) => el('label', {}, label,
      el('select', { onchange: (e) => { f[key] = e.target.value; changed(); } },
        options.map(([v, l]) => el('option', { value: v, selected: v === f[key] }, l))));

    const price = el('output', {}, f.maxPrice ? money(f.maxPrice) : 'Any');
    const slider = el('input', { type: 'range', min: 10000, max: 100000, step: 1000,
      value: f.maxPrice || 100000, oninput: (e) => {
        f.maxPrice = Number(e.target.value) >= 100000 ? '' : e.target.value;
        price.textContent = f.maxPrice ? money(f.maxPrice) : 'Any';
        changed();
      } });

    const startInput = el('input', { type: 'date', min: today(), value: f.start, onchange: (e) => {
      f.start = e.target.value;
      endInput.min = f.start ? addDays(f.start, 1) : today();
      if (f.start && f.end && f.end <= f.start) { f.end = addDays(f.start, 1); endInput.value = f.end; }
      changed();
    } });
    const endInput = el('input', { type: 'date', min: f.start ? addDays(f.start, 1) : today(), value: f.end,
      onchange: (e) => { f.end = e.target.value; changed(); } });

    const classChips = el('div', { class: 'chips' }, [['', 'All'], ...Object.entries(CLASS_LABEL)].map(([v, l]) =>
      el('button', { type: 'button', class: 'chip' + (f.carClass === v ? ' on' : ''), onclick: (e) => {
        f.carClass = v;
        classChips.querySelectorAll('.chip').forEach((c) => c.classList.remove('on'));
        e.currentTarget.classList.add('on');
        changed();
      } }, l)));

    const sidebar = el('aside', { class: 'filters' },
      el('div', { class: 'filters-head' }, el('h2', {}, 'Filters'),
        el('button', { type: 'button', class: 'link', onclick: () => go('/cars') }, 'Reset')),
      select('city', 'City', [['', 'All cities'], ...cityList(locations).map((c) => [c, c])]),
      el('label', {}, 'Pick-up date', startInput),
      el('label', {}, 'Return date', endInput),
      el('div', { class: 'field' }, el('span', { class: 'label' }, 'Car class'), classChips),
      select('transmission', 'Transmission', [['', 'Any'], ['AUTOMATIC', 'Automatic'], ['MANUAL', 'Manual']]),
      select('fuel', 'Fuel', [['', 'Any'], ...Object.entries(FUEL_LABEL)]),
      select('minSeats', 'Seats', [['', 'Any'], ['5', '5 or more'], ['7', '7 or more']]),
      el('label', {}, el('span', { class: 'row' }, 'Max price per day', price), slider));

    const header = el('div', { class: 'catalog-head' },
      el('div', {}, el('h1', {}, 'Choose your car'), count),
      el('label', { class: 'inline' }, 'Sort by',
        el('select', { onchange: (e) => { f.sort = e.target.value; changed(); } },
          [['price_asc', 'Price: low to high'], ['price_desc', 'Price: high to low'], ['newest', 'Newest']]
            .map(([v, l]) => el('option', { value: v, selected: v === f.sort }, l)))));

    render(el('div', { class: 'page catalog' }, sidebar, el('section', {}, header, results)));
    load();
  });

  on('/cars/([0-9a-f-]+)', async ([id]) => {
    render(el('div', { class: 'page' }, skeleton(1)));
    const [carResponse, locations] = await Promise.all([api('GET', API + '/cars/' + id), getLocations()]);
    if (!ok(carResponse)) {
      render(empty('Car not found', explain(carResponse), el('a', { class: 'btn primary', href: '#/cars' }, 'Browse cars')));
      return;
    }
    const car = carResponse.json;
    const where = locations.find((l) => l.id === car.locationId);

    const state = { start: addDays(today(), 1), end: addDays(today(), 4), childSeat: false, gps: false, ok: false };
    const lines = el('div', { class: 'quote-lines' });
    const note = el('div', { class: 'note' });
    const book = el('button', { class: 'btn primary lg block', type: 'button', disabled: true }, 'Book now');
    const endInput = el('input', { type: 'date', min: addDays(state.start, 1), value: state.end });
    const startInput = el('input', { type: 'date', min: today(), value: state.start });
    let ticket = 0;
    let timer = null;

    function line(label, value, tone) {
      return el('div', { class: 'qline' + (tone ? ' ' + tone : '') }, el('span', {}, label), el('b', {}, value));
    }

    async function refresh() {
      const mine = ++ticket;
      book.disabled = true;
      state.ok = false;
      if (!state.start || !state.end || state.end <= state.start) {
        lines.replaceChildren();
        note.className = 'note bad';
        note.textContent = 'Return date must be after the pick-up date.';
        return;
      }
      const q = new URLSearchParams({ start: state.start, end: state.end, childSeat: state.childSeat, gps: state.gps });
      const [quote, free] = await Promise.all([
        api('GET', API + '/cars/' + id + '/quote?' + q.toString()),
        api('GET', API + '/cars?' + new URLSearchParams({ start: state.start, end: state.end, city: car.city, carClass: car.carClass }).toString())
      ]);
      if (mine !== ticket) return;
      if (!ok(quote)) {
        lines.replaceChildren();
        note.className = 'note bad';
        note.textContent = explain(quote);
        return;
      }
      const p = quote.json;
      const available = ok(free) && free.json.some((c) => c.id === id);
      lines.replaceChildren(
        line(money(p.pricePerDay) + ' \u00d7 ' + p.days + (p.days === 1 ? ' day' : ' days'), money(p.base)),
        p.discountPercent ? line('Long rental discount ' + p.discountPercent + '%', '\u2212 ' + money(p.discount), 'good') : null,
        Number(p.extras) ? line('Extras', money(p.extras)) : null,
        line('Total', money(p.total), 'total'));
      if (available) {
        note.className = 'note good';
        note.textContent = 'Available for these dates.';
        state.ok = true;
        book.disabled = false;
      } else {
        note.className = 'note bad';
        note.textContent = 'This car is already booked for these dates. Try other dates.';
      }
    }

    function changed() {
      clearTimeout(timer);
      timer = setTimeout(refresh, 200);
    }

    startInput.addEventListener('change', () => {
      state.start = startInput.value;
      endInput.min = state.start ? addDays(state.start, 1) : today();
      if (state.start && state.end <= state.start) { state.end = addDays(state.start, 1); endInput.value = state.end; }
      changed();
    });
    endInput.addEventListener('change', () => { state.end = endInput.value; changed(); });

    const extra = (key, label, hint) => el('label', { class: 'check' },
      el('input', { type: 'checkbox', onchange: (e) => { state[key] = e.target.checked; changed(); } }),
      el('span', {}, label, el('small', {}, hint)));

    const panel = el('aside', { class: 'booking' },
      el('div', { class: 'booking-price' }, el('b', {}, money(car.pricePerDay)), el('span', {}, ' / day')),
      el('div', { class: 'two' }, el('label', {}, 'Pick-up', startInput), el('label', {}, 'Return', endInput)),
      extra('childSeat', 'Child seat', '+1 500 \u20b8 per day'),
      extra('gps', 'GPS navigator', '+1 000 \u20b8 per day'),
      lines, note, book,
      el('p', { class: 'fine' }, 'Free cancellation before the car is handed over.'));

    book.addEventListener('click', async () => {
      if (!requireLogin()) return;
      if (me.role !== 'USER' && me.role !== 'MANAGER') {
        toast('Admins can browse but not book.', true);
        return;
      }
      book.disabled = true;
      const r = await api('POST', API + '/rental-requests', {
        carId: id, startDate: state.start, endDate: state.end, childSeat: state.childSeat, gps: state.gps
      });
      if (r.status === 201) {
        const b = r.json;
        panel.replaceChildren(
          el('div', { class: 'success' },
            el('div', { class: 'success-ico' }, icon('check', 30)),
            el('h3', {}, 'Request sent'),
            el('p', {}, 'Booking ', el('b', {}, b.businessKey), ' for ', car.name, ' is waiting for confirmation.'),
            el('div', { class: 'qline' }, el('span', {}, 'Dates'), el('b', {}, fmtDate(b.startDate) + ' \u2013 ' + fmtDate(b.endDate))),
            el('div', { class: 'qline total' }, el('span', {}, 'Total'), el('b', {}, money(b.totalPrice))),
            el('a', { class: 'btn primary block', href: '#/bookings' }, 'Go to my bookings')));
      } else {
        fail(r);
        refresh();
      }
    });

    const specs = [['Year', car.year], ['Class', CLASS_LABEL[car.carClass]], ['Transmission', TRANS_LABEL[car.transmission]],
      ['Fuel', FUEL_LABEL[car.fuel]], ['Seats', car.seats]];
    const mapBox = el('div', { class: 'mini-map', id: 'mini-map' });

    const similar = (await api('GET', API + '/cars?carClass=' + car.carClass)).json || [];
    const others = similar.filter((c) => c.id !== id).slice(0, 3);

    render(el('div', { class: 'page detail' },
      el('div', { class: 'crumbs' }, el('a', { href: '#/cars' }, 'Cars'), ' / ', car.name),
      el('div', { class: 'detail-grid' },
        el('div', {},
          el('div', { class: 'gallery' }, carImg(car.photo, car.name)),
          el('h1', {}, car.name, el('span', { class: 'tag inline' }, CLASS_LABEL[car.carClass])),
          el('div', { class: 'sub lg' }, icon('pin', 17), car.location + ', ' + car.city),
          el('div', { class: 'spec-grid' }, specs.map(([k, v]) => el('div', {}, el('span', {}, k), el('b', {}, String(v))))),
          el('h2', {}, 'About this car'), el('p', { class: 'desc' }, car.description),
          el('h2', {}, 'Pickup location'),
          el('p', { class: 'desc' }, where ? where.name + ', ' + where.address : car.location),
          mapBox),
        panel),
      others.length ? el('section', { class: 'section' }, el('div', { class: 'section-head' }, el('h2', {}, 'Similar cars')),
        el('div', { class: 'grid cars' }, others.map(carCard))) : null));

    refresh();
    if (where) {
      loadLeaflet().then((L) => {
        if (!document.body.contains(mapBox)) return;
        const map = L.map(mapBox, { scrollWheelZoom: false }).setView([where.lat, where.lng], 14);
        mapTiles(L, map);
        L.marker([where.lat, where.lng]).addTo(map).bindPopup(where.name);
      }).catch(() => { mapBox.textContent = 'Map is unavailable right now.'; });
    }
  });

  on('/map', async () => {
    const locations = await getLocations();
    const mapBox = el('div', { class: 'big-map', id: 'big-map' });
    const list = el('div', { class: 'loc-panel' });
    render(el('div', { class: 'page' },
      el('div', { class: 'catalog-head' }, el('div', {}, el('h1', {}, 'Pickup points'),
        el('div', { class: 'count' }, locations.length + ' points in ' + cityList(locations).length + ' cities'))),
      el('div', { class: 'map-layout' }, mapBox, list)));
    let markers = [];
    let map = null;
    list.replaceChildren(...locations.map((l, i) => el('button', { type: 'button', class: 'loc card-lite', onclick: () => {
      if (map) { map.flyTo([l.lat, l.lng], 14); markers[i].openPopup(); }
    } }, icon('pin', 18), el('div', {}, el('b', {}, l.name), el('span', {}, l.address + ', ' + l.city)),
      el('em', {}, l.cars + ' cars'))));
    try {
      const L = await loadLeaflet();
      if (!document.body.contains(mapBox)) return;
      map = L.map(mapBox).setView([47.5, 70], 5);
      mapTiles(L, map);
      markers = locations.map((l) => {
        const popup = el('div', { class: 'pop' }, el('b', {}, l.name), el('span', {}, l.address),
          el('a', { href: '#/cars?loc=' + encodeURIComponent(l.name) }, l.cars + ' cars here \u2192'));
        return L.marker([l.lat, l.lng]).addTo(map).bindPopup(popup);
      });
      if (locations.length) map.fitBounds(L.latLngBounds(locations.map((l) => [l.lat, l.lng])).pad(0.3));
    } catch (e) {
      mapBox.replaceChildren(empty('Map is unavailable', 'The map library did not load. The list still works.'));
    }
  });

  async function doLogin(username, password) {
    const r = await api('POST', API + '/auth/login', { username, password });
    if (r.status !== 200) return r;
    accessToken = r.json.accessToken;
    sessionEndsAt = Date.now() + r.json.expiresIn * 1000;
    const profile = await api('GET', API + '/users/me');
    if (profile.status !== 200) {
      signOut();
      return profile;
    }
    me = profile.json;
    renderNav();
    return r;
  }

  function field(label, input, hint) {
    return el('label', { class: 'f' }, el('span', {}, label), input, hint ? el('small', {}, hint) : null);
  }

  function authShell(title, subtitle, content) {
    return el('div', { class: 'auth-page' },
      el('div', { class: 'auth-art' },
        el('img', { src: '/favicon.svg', alt: '', width: 56, height: 56 }),
        el('h2', {}, 'Your next road starts here'),
        el('ul', {}, ['Cars in three cities', 'Prices shown before you book', 'Free cancellation before pickup']
          .map((t) => el('li', {}, icon('check', 18), t)))),
      el('div', { class: 'auth-card' }, el('h1', {}, title), el('p', { class: 'muted' }, subtitle), content));
  }

  on('/login', (_, params) => {
    if (me) { go('/'); return; }
    const next = params.get('next') || '/';
    const username = el('input', { type: 'text', autocomplete: 'username', required: true, autofocus: true });
    const password = el('input', { type: 'password', autocomplete: 'current-password', required: true });
    const error = el('p', { class: 'form-error', hidden: true });
    const submit = el('button', { class: 'btn primary lg block', type: 'submit' }, 'Sign in');

    async function attempt(u, p) {
      error.hidden = true;
      submit.disabled = true;
      const r = await doLogin(u, p);
      submit.disabled = false;
      if (r.status === 200) {
        toast('Welcome back, ' + me.fullName.split(' ')[0] + '!');
        go(next.startsWith('/login') ? '/' : next);
      } else {
        const e = r.json || {};
        error.textContent = explain(r) + (e.code ? ' (' + e.code + ')' : '') + (e.correlationId ? ' \u00b7 ref ' + e.correlationId : '');
        error.hidden = false;
      }
    }

    const form = el('form', { class: 'stack', onsubmit: (e) => { e.preventDefault(); attempt(username.value.trim(), password.value); } },
      field('Username', username), field('Password', password), error, submit);

    const demo = el('details', { class: 'demo' },
      el('summary', {}, 'For reviewers'),
      el('p', {}, 'Dev-only accounts. They exist only on a database seeded with the dev profile.'),
      el('div', { class: 'chips' }, [['user', 'user-dev', 'Customer'], ['manager', 'manager-dev', 'Manager'], ['admin', 'admin-dev', 'Admin']]
        .map(([u, p, l]) => el('button', { type: 'button', class: 'chip', onclick: () => { username.value = u; password.value = p; } },
          l + ' (' + u + ')'))));

    render(authShell('Sign in', 'Welcome back to MoonRent.',
      el('div', {}, form, el('p', { class: 'switch' }, 'New to MoonRent? ',
        el('a', { href: '#/register' }, 'Create an account')), demo)));
  });

  on('/register', () => {
    if (me) { go('/'); return; }
    const inputs = {
      fullName: el('input', { type: 'text', maxlength: 100, required: true, autocomplete: 'name' }),
      phone: el('input', { type: 'tel', maxlength: 30, autocomplete: 'tel', placeholder: '+7 700 000 00 00' }),
      username: el('input', { type: 'text', minlength: 3, maxlength: 32, pattern: '[A-Za-z0-9._\\-]+', required: true, autocomplete: 'username' }),
      email: el('input', { type: 'email', maxlength: 120, required: true, autocomplete: 'email' }),
      password: el('input', { type: 'password', minlength: 8, maxlength: 72, required: true, autocomplete: 'new-password' }),
      repeat: el('input', { type: 'password', minlength: 8, maxlength: 72, required: true, autocomplete: 'new-password' })
    };
    const error = el('p', { class: 'form-error', hidden: true });
    const submit = el('button', { class: 'btn primary lg block', type: 'submit' }, 'Create account');

    const form = el('form', { class: 'stack', onsubmit: async (e) => {
      e.preventDefault();
      error.hidden = true;
      if (inputs.password.value !== inputs.repeat.value) {
        error.textContent = 'The two passwords are not the same';
        error.hidden = false;
        return;
      }
      submit.disabled = true;
      const r = await api('POST', API + '/auth/register', {
        username: inputs.username.value.trim(), email: inputs.email.value.trim(), password: inputs.password.value,
        fullName: inputs.fullName.value.trim(), phone: inputs.phone.value.trim() || null
      });
      if (r.status !== 201) {
        submit.disabled = false;
        error.textContent = explain(r);
        error.hidden = false;
        return;
      }
      const login = await doLogin(inputs.username.value.trim(), inputs.password.value);
      submit.disabled = false;
      if (login.status === 200) {
        toast('Welcome to MoonRent, ' + me.fullName.split(' ')[0] + '!');
        go('/cars');
      } else {
        go('/login');
      }
    } },
      el('div', { class: 'two' }, field('Full name', inputs.fullName), field('Phone', inputs.phone)),
      el('div', { class: 'two' }, field('Username', inputs.username, 'Letters, digits, dot, dash, underscore'),
        field('Email', inputs.email)),
      el('div', { class: 'two' }, field('Password', inputs.password, 'At least 8 characters'), field('Repeat password', inputs.repeat)),
      error, submit);

    render(authShell('Create your account', 'It takes a minute. Your password is stored as a BCrypt hash.',
      el('div', {}, form, el('p', { class: 'switch' }, 'Already have an account? ', el('a', { href: '#/login' }, 'Sign in')))));
  });

  function timeline(status) {
    const steps = [['REQUESTED', 'Requested'], ['APPROVED', 'Confirmed'], ['RENTED', 'Picked up']];
    if (status === 'REJECTED' || status === 'CANCELLED') {
      return el('div', { class: 'timeline stopped' }, el('span', { class: 'tl-step done' }, 'Requested'),
        el('span', { class: 'tl-step stop' }, STATUS[status][0]));
    }
    const at = steps.findIndex(([s]) => s === status);
    return el('div', { class: 'timeline' }, steps.map(([s, label], i) =>
      el('span', { class: 'tl-step' + (i <= at ? ' done' : '') }, label)));
  }

  function bookingCard(b, onCancel) {
    const cancellable = b.status === 'REQUESTED' || b.status === 'APPROVED';
    return el('article', { class: 'booking-card' },
      carImg(b.photo, b.carName || b.title),
      el('div', { class: 'bc-body' },
        el('div', { class: 'bc-top' }, el('h3', {}, b.carName || b.title), statusBadge(b.status)),
        el('div', { class: 'sub' }, icon('pin', 15), (b.city || '') + ' \u00b7 ' + b.businessKey),
        el('div', { class: 'sub' }, icon('calendar', 15), b.startDate ? fmtDate(b.startDate) + ' \u2013 ' + fmtDate(b.endDate) +
          ' (' + daysBetween(b.startDate, b.endDate) + ' days)' : 'No dates'),
        timeline(b.status),
        el('div', { class: 'bc-foot' },
          el('b', {}, b.totalPrice ? money(b.totalPrice) : ''),
          cancellable ? el('button', { class: 'btn ghost sm', type: 'button', onclick: () => onCancel(b) }, 'Cancel booking') : null)));
  }

  on('/bookings', async () => {
    if (!requireRole('USER', 'MANAGER')) return;
    const list = el('div', { class: 'stack' }, skeleton(2));
    let tab = 'active';
    let items = [];
    const tabs = el('div', { class: 'tabs' });

    function draw() {
      const active = items.filter((b) => b.status === 'REQUESTED' || b.status === 'APPROVED');
      const past = items.filter((b) => !(b.status === 'REQUESTED' || b.status === 'APPROVED'));
      tabs.replaceChildren(...[['active', 'Active (' + active.length + ')'], ['past', 'History (' + past.length + ')']].map(([k, l]) =>
        el('button', { type: 'button', class: 'tab' + (tab === k ? ' on' : ''), onclick: () => { tab = k; draw(); } }, l)));
      const shown = tab === 'active' ? active : past;
      list.replaceChildren(...(shown.length ? shown.map((b) => bookingCard(b, cancel))
        : [empty(tab === 'active' ? 'No active bookings' : 'No past bookings',
          'Find a car for your next trip.', el('a', { class: 'btn primary', href: '#/cars' }, 'Browse cars'))]));
    }

    async function cancel(b) {
      if (!window.confirm('Cancel booking ' + b.businessKey + '?')) return;
      const r = await api('POST', API + '/rental-requests/' + b.id + '/cancel');
      if (ok(r)) { toast('Booking ' + b.businessKey + ' cancelled'); load(); } else fail(r);
    }

    async function load() {
      const r = await api('GET', API + '/rental-requests');
      if (!ok(r)) { list.replaceChildren(empty('Could not load bookings', explain(r))); return; }
      items = r.json.filter((b) => me.role === 'USER' || b.customer === me.username);
      draw();
    }

    render(el('div', { class: 'page narrow' }, el('h1', {}, 'My bookings'), tabs, list));
    load();
  });

  on('/profile', () => {
    if (!requireLogin()) return;
    const fullName = el('input', { type: 'text', maxlength: 100, required: true, value: me.fullName });
    const phone = el('input', { type: 'tel', maxlength: 30, value: me.phone || '' });
    const left = el('span', { class: 'mono' });
    const tick = () => {
      const s = Math.max(0, Math.round((sessionEndsAt - Date.now()) / 1000));
      left.textContent = Math.floor(s / 60) + ':' + String(s % 60).padStart(2, '0');
    };
    tick();
    const timer = setInterval(() => { if (!document.body.contains(left)) clearInterval(timer); else tick(); }, 1000);
    const form = el('form', { class: 'stack', onsubmit: async (e) => {
      e.preventDefault();
      const r = await api('PATCH', API + '/users/me', { fullName: fullName.value.trim(), phone: phone.value.trim() || null });
      if (ok(r)) { me = r.json; renderNav(); toast('Profile saved'); } else fail(r);
    } },
      el('div', { class: 'two' }, field('Full name', fullName), field('Phone', phone)),
      el('div', { class: 'two' }, field('Username', el('input', { type: 'text', value: me.username, disabled: true })),
        field('Email', el('input', { type: 'text', value: me.email, disabled: true }))),
      el('button', { class: 'btn primary', type: 'submit' }, 'Save changes'));
    render(el('div', { class: 'page narrow' }, el('h1', {}, 'Profile'),
      el('div', { class: 'card-lite profile-head' },
        el('div', { class: 'avatar big' }, me.fullName.split(/\s+/).map((p) => p[0]).slice(0, 2).join('').toUpperCase()),
        el('div', {}, el('b', {}, me.fullName), el('div', {}, roleBadge(me.role)),
          el('small', { class: 'muted' }, 'Member since ' + fmtDate(String(me.createdAt).slice(0, 10))))),
      el('div', { class: 'card-lite' }, form),
      el('div', { class: 'card-lite session' }, el('div', {}, el('b', {}, 'Session'),
        el('p', { class: 'muted' }, 'For your safety you are signed out automatically. Time left: ', left)),
        el('button', { class: 'btn ghost', type: 'button', onclick: () => { signOut(); toast('Signed out'); go('/'); } }, 'Sign out'))));
  });

  const STAFF_TABS = {
    MANAGER: [['requests', 'Requests'], ['fleet', 'Fleet'], ['users', 'People']],
    ADMIN: [['overview', 'Overview'], ['requests', 'Requests'], ['users', 'People']]
  };

  on('/staff(?:/([a-z]+))?', async ([tab]) => {
    if (!requireRole('MANAGER', 'ADMIN')) return;
    const tabs = STAFF_TABS[me.role];
    const current = tabs.some(([k]) => k === tab) ? tab : tabs[0][0];
    const body = el('div', { class: 'staff-body' }, skeleton(2));
    render(el('div', { class: 'page wide' },
      el('div', { class: 'catalog-head' }, el('div', {}, el('h1', {}, me.role === 'ADMIN' ? 'Dashboard' : 'Manage MoonRent'),
        el('div', { class: 'count' }, me.role === 'ADMIN' ? 'Read-only overview of the business' : 'Approve bookings, run the fleet and give access'))),
      el('div', { class: 'tabs' }, tabs.map(([k, l]) => el('a', { class: 'tab' + (k === current ? ' on' : ''), href: '#/staff/' + k }, l))),
      body));
    if (current === 'overview') await overviewTab(body);
    if (current === 'requests') await requestsTab(body);
    if (current === 'fleet') await fleetTab(body);
    if (current === 'users') await usersTab(body);
  });

  async function overviewTab(body) {
    const [requests, users, cars] = await Promise.all([api('GET', API + '/rental-requests'),
      api('GET', API + '/users'), api('GET', API + '/cars/all')]);
    if (!ok(requests) || !ok(users) || !ok(cars)) { body.replaceChildren(empty('Could not load the overview', explain(requests))); return; }
    const rs = requests.json;
    const count = (list, key, value) => list.filter((x) => x[key] === value).length;
    const booked = rs.filter((r) => r.status === 'APPROVED' || r.status === 'RENTED')
      .reduce((sum, r) => sum + Number(r.totalPrice || 0), 0);
    const stat = (value, label) => el('div', { class: 'stat' }, el('b', {}, value), el('span', {}, label));
    const bars = ['REQUESTED', 'APPROVED', 'RENTED', 'REJECTED', 'CANCELLED'].map((s) => {
      const n = count(rs, 'status', s);
      const width = rs.length ? Math.round((n / rs.length) * 100) : 0;
      return el('div', { class: 'bar' }, statusBadge(s), el('div', { class: 'track' }, el('i', { style: 'width:' + width + '%' })), el('b', {}, String(n)));
    });
    body.replaceChildren(
      el('div', { class: 'stats' },
        stat(String(users.json.length), 'people registered'), stat(String(count(users.json, 'role', 'USER')), 'customers'),
        stat(String(cars.json.length), 'cars in the fleet'), stat(String(rs.length), 'bookings'),
        stat(money(booked), 'confirmed booking value')),
      el('div', { class: 'card-lite' }, el('h2', {}, 'Bookings by status'), el('div', { class: 'bars' }, bars)),
      el('div', { class: 'card-lite' }, el('h2', {}, 'Latest bookings'), bookingTable(rs.slice(0, 6), null)));
  }

  function bookingTable(rows, actions) {
    if (!rows.length) return empty('No bookings yet', 'New bookings will show up here.');
    return el('div', { class: 'table-wrap' }, el('table', {},
      el('thead', {}, el('tr', {}, ['Booking', 'Customer', 'Car', 'Dates', 'Total', 'Status', actions ? '' : null]
        .filter((h) => h !== null).map((h) => el('th', {}, h)))),
      el('tbody', {}, rows.map((r) => el('tr', {},
        el('td', {}, el('b', {}, r.businessKey)),
        el('td', {}, r.customer || '-'),
        el('td', {}, (r.carName || r.title), el('small', {}, r.city || '')),
        el('td', {}, r.startDate ? fmtDate(r.startDate) + ' \u2013 ' + fmtDate(r.endDate) : '-'),
        el('td', {}, r.totalPrice ? money(r.totalPrice) : '-'),
        el('td', {}, statusBadge(r.status)),
        actions ? el('td', {}, el('div', { class: 'actions' }, actions(r))) : null)))));
  }

  async function requestsTab(body) {
    const manager = me.role === 'MANAGER';
    let rows = [];
    let filter = '';
    const holder = el('div', {});
    const chips = el('div', { class: 'chips' });

    async function act(r, verb, label) {
      const res = await api('POST', API + '/rental-requests/' + r.id + '/' + verb);
      if (ok(res)) { toast(r.businessKey + ': ' + label); load(); } else fail(res);
    }

    function actions(r) {
      const list = [];
      if (r.status === 'REQUESTED') {
        list.push(el('button', { class: 'btn ok sm', type: 'button', onclick: () => act(r, 'approve', 'confirmed') }, 'Approve'));
        list.push(el('button', { class: 'btn danger sm', type: 'button', onclick: () => act(r, 'reject', 'declined') }, 'Reject'));
      }
      if (r.status === 'APPROVED') {
        list.push(el('button', { class: 'btn primary sm', type: 'button', onclick: () => act(r, 'rent', 'handed over') }, 'Hand over'));
        list.push(el('button', { class: 'btn ghost sm', type: 'button', onclick: () => act(r, 'cancel', 'cancelled') }, 'Cancel'));
      }
      return list;
    }

    function draw() {
      chips.replaceChildren(...[['', 'All'], ...Object.entries(STATUS).map(([k, v]) => [k, v[0]])].map(([k, l]) =>
        el('button', { type: 'button', class: 'chip' + (filter === k ? ' on' : ''), onclick: () => { filter = k; draw(); } },
          l + (k ? ' (' + rows.filter((r) => r.status === k).length + ')' : ' (' + rows.length + ')'))));
      holder.replaceChildren(bookingTable(rows.filter((r) => !filter || r.status === filter), manager ? actions : null));
    }

    async function load() {
      const r = await api('GET', API + '/rental-requests');
      if (!ok(r)) { holder.replaceChildren(empty('Could not load bookings', explain(r))); return; }
      rows = r.json;
      draw();
    }

    body.replaceChildren(el('div', { class: 'card-lite' }, chips, holder));
    await load();
  }

  async function fleetTab(body) {
    const locations = await getLocations();
    const holder = el('div', {});
    const form = el('form', { class: 'stack card-lite', hidden: true });
    const fields = {
      brand: el('input', { type: 'text', required: true, maxlength: 60 }),
      model: el('input', { type: 'text', required: true, maxlength: 60 }),
      year: el('input', { type: 'number', required: true, min: 2000, max: 2100, value: new Date().getFullYear() }),
      carClass: el('select', {}, Object.entries(CLASS_LABEL).map(([v, l]) => el('option', { value: v }, l))),
      transmission: el('select', {}, Object.entries(TRANS_LABEL).map(([v, l]) => el('option', { value: v }, l))),
      fuel: el('select', {}, Object.entries(FUEL_LABEL).map(([v, l]) => el('option', { value: v }, l))),
      seats: el('input', { type: 'number', required: true, min: 2, max: 9, value: 5 }),
      pricePerDay: el('input', { type: 'number', required: true, min: 1000, step: 500, value: 20000 }),
      locationId: el('select', {}, locations.map((l) => el('option', { value: l.id }, l.name))),
      photo: el('input', { type: 'text', maxlength: 200, placeholder: '/img/cars/your-photo.svg (optional)' }),
      description: el('textarea', { required: true, maxlength: 400, rows: 3 })
    };
    form.append(
      el('h2', {}, 'Add a car'),
      el('div', { class: 'two' }, field('Brand', fields.brand), field('Model', fields.model)),
      el('div', { class: 'three' }, field('Year', fields.year), field('Seats', fields.seats), field('Price per day, \u20b8', fields.pricePerDay)),
      el('div', { class: 'three' }, field('Class', fields.carClass), field('Transmission', fields.transmission), field('Fuel', fields.fuel)),
      el('div', { class: 'two' }, field('Pickup point', fields.locationId), field('Photo path', fields.photo)),
      field('Description', fields.description),
      el('div', { class: 'row-end' },
        el('button', { class: 'btn ghost', type: 'button', onclick: () => { form.hidden = true; } }, 'Close'),
        el('button', { class: 'btn primary', type: 'submit' }, 'Add to fleet')));
    form.addEventListener('submit', async (e) => {
      e.preventDefault();
      const payload = {};
      Object.entries(fields).forEach(([k, input]) => { payload[k] = input.value; });
      payload.year = Number(payload.year);
      payload.seats = Number(payload.seats);
      payload.pricePerDay = Number(payload.pricePerDay);
      if (!payload.photo.trim()) delete payload.photo;
      const r = await api('POST', API + '/cars', payload);
      if (r.status === 201) { toast(r.json.name + ' added to the fleet'); form.hidden = true; form.reset(); load(); } else fail(r);
    });

    async function toggle(car) {
      const r = await api('PATCH', API + '/cars/' + car.id + '/active', { active: !car.active });
      if (ok(r)) { toast(car.name + (car.active ? ' is hidden' : ' is visible')); load(); } else fail(r);
    }

    async function load() {
      const r = await api('GET', API + '/cars/all');
      if (!ok(r)) { holder.replaceChildren(empty('Could not load the fleet', explain(r))); return; }
      holder.replaceChildren(el('div', { class: 'table-wrap' }, el('table', {},
        el('thead', {}, el('tr', {}, ['Car', 'Class', 'Pickup point', 'Price / day', 'Catalog', ''].map((h) => el('th', {}, h)))),
        el('tbody', {}, r.json.map((c) => el('tr', { class: c.active ? '' : 'dim' },
          el('td', {}, el('div', { class: 'thumb-row' }, carImg(c.photo, ''), el('div', {}, el('b', {}, c.name), el('small', {}, String(c.year))))),
          el('td', {}, CLASS_LABEL[c.carClass]),
          el('td', {}, c.location + ', ' + c.city),
          el('td', {}, money(c.pricePerDay)),
          el('td', {}, el('span', { class: 'badge ' + (c.active ? 'ok' : 'muted') }, c.active ? 'Visible' : 'Hidden')),
          el('td', {}, el('div', { class: 'actions' }, el('button', { class: 'btn ghost sm', type: 'button', onclick: () => toggle(c) },
            c.active ? 'Hide' : 'Show')))))))));
    }

    body.replaceChildren(
      el('div', { class: 'toolbar' }, el('button', { class: 'btn primary', type: 'button', onclick: () => { form.hidden = !form.hidden; } },
        icon('plus', 16), 'Add car')),
      form, el('div', { class: 'card-lite' }, holder));
    await load();
  }

  async function usersTab(body) {
    const editable = me.role === 'MANAGER';
    const holder = el('div', {});

    async function changeRole(user, role, select) {
      const r = await api('PATCH', API + '/users/' + user.id + '/role', { role });
      if (ok(r)) toast(user.username + ' is now ' + ROLE_LABEL[role] + '. It applies at their next sign in.');
      else { fail(r); select.value = user.role; }
    }

    async function changeStatus(user) {
      const next = user.status === 'ACTIVE' ? 'BLOCKED' : 'ACTIVE';
      const r = await api('PATCH', API + '/users/' + user.id + '/status', { status: next });
      if (ok(r)) { toast(user.username + (next === 'BLOCKED' ? ' is blocked' : ' is active again')); load(); } else fail(r);
    }

    async function load() {
      const r = await api('GET', API + '/users');
      if (!ok(r)) { holder.replaceChildren(empty('Could not load people', explain(r))); return; }
      holder.replaceChildren(el('div', { class: 'table-wrap' }, el('table', {},
        el('thead', {}, el('tr', {}, ['Person', 'Email', 'Role', 'Account', 'Joined', editable ? '' : null].filter((h) => h !== null)
          .map((h) => el('th', {}, h)))),
        el('tbody', {}, r.json.map((u) => {
          const locked = u.id === me.id || u.role === 'ADMIN';
          let roleCell = roleBadge(u.role);
          if (editable && !locked) {
            const select = el('select', { 'aria-label': 'Role of ' + u.username },
              ['USER', 'MANAGER'].map((role) => el('option', { value: role, selected: role === u.role }, ROLE_LABEL[role])));
            select.addEventListener('change', () => changeRole(u, select.value, select));
            roleCell = select;
          }
          return el('tr', {},
            el('td', {}, el('b', {}, u.fullName), el('small', {}, '@' + u.username)),
            el('td', {}, u.email), el('td', {}, roleCell),
            el('td', {}, el('span', { class: 'badge ' + (u.status === 'ACTIVE' ? 'ok' : 'bad') }, u.status === 'ACTIVE' ? 'Active' : 'Blocked')),
            el('td', {}, fmtDate(String(u.createdAt).slice(0, 10))),
            editable ? el('td', {}, el('div', { class: 'actions' }, locked ? null :
              el('button', { class: 'btn sm ' + (u.status === 'ACTIVE' ? 'danger' : 'ok'), type: 'button', onclick: () => changeStatus(u) },
                u.status === 'ACTIVE' ? 'Block' : 'Unblock'))) : null);
        })))));
    }

    body.replaceChildren(el('div', { class: 'card-lite' },
      editable ? el('p', { class: 'muted' }, 'New accounts start as customers. Make someone a manager here. A role change applies at their next sign in. Your own account and admin accounts are locked.') : null,
      holder));
    await load();
  }

  document.addEventListener('click', () => {
    document.querySelectorAll('.menu').forEach((m) => { m.hidden = true; });
  });
  $('burger').addEventListener('click', () => {
    const open = $('nav').classList.toggle('open');
    $('burger').setAttribute('aria-expanded', String(open));
  });
  window.addEventListener('hashchange', route);
  setInterval(() => {
    if (me && sessionEndsAt && Date.now() > sessionEndsAt) {
      signOut();
      toast('Your session ended. Please sign in again.', true);
      go('/login');
    }
  }, 15000);
  route();
})();
