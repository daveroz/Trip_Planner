/* Figures the web app works out from made-up trips, for the native one to match: node cases.js <out.json> [backup.json] */
const fs = require('fs'), R = require('path').join(__dirname, '../../js/');
global.localStorage = { getItem: () => null, setItem() {} };
global.TripData = require(R + 'data.js'); global.TripI18n = require(R + 'i18n.js'); const M = require(R + 'model.js'); require(R + 'store.js');
const D = global.TripData, S = global.TripStore;
let seed = 11; const rnd = () => { seed = (seed * 1103515245 + 12345) & 0x7fffffff; return seed / 0x7fffffff; };
const int = (a, b) => a + Math.floor(rnd() * (b - a + 1)), pick = (a) => a[int(0, a.length - 1)], maybe = (p, v) => (rnd() < p ? v : undefined), own = (hi) => (rnd() < .5 ? null : Math.round(rnd() * hi * 100) / 100);
let n = 0; const id = () => 'i' + n++;
const COINS = ['EUR', 'USD', 'COP', 'JPY', 'GBP', 'MXN', 'THB', 'ISK', 'CHF', 'BRL', 'XAF'];
function section(c) {
  const items = Array.from({ length: int(0, 4) }, () => ({ id: id(), name: pick(['Lunch', 'Taxi', '', 'Ferry']), price: Math.round(rnd() * 30000) / 100, who: pick(['group', 'person']), often: pick(['once', 'day', 'night']), count: int(1, 4) }));
  const spent = {}; for (const it of [...items, { id: 'all' }, { id: 'gone' }]) if (rnd() < .4) spent[it.id] = Array.from({ length: int(1, 3) }, () => ({ id: id(), amount: Math.round(rnd() * 50000) / 100, at: 1.7e12 + int(0, 1e9) }));
  const s = { currency: pick(['local', 'foreign']), pay: pick(['card', 'cash']), items, spent, extras: rnd() < .4 ? [{ id: id(), name: 'Souvenirs' }] : [] };
  if (c === 'flights') Object.assign(s, { airline: pick([...D.AIRLINES.map((a) => a.id), 'custom', 'nobody']), haul: pick(['short', 'long']), roundTrip: rnd() < .6, stops: int(0, 2), seat: pick(['none', 'standard', 'extra']), seatPrice: own(90), cabin: rnd() < .5, cabinPrice: own(70) },
    rnd() < .25 ? { bags: int(0, 2), bagPrice: own(150) } : { bagCount: int(0, 9), bagFirst: own(80), bagSecond: own(120) });
  if (c === 'stays') { const by = {}; for (let k = int(0, 3); k > 0; k--) by[int(1, 9)] = int(20, 400);
    Object.assign(s, { platform: pick(Object.keys(D.STAYS)), nights: maybe(.3, int(0, 20)), cleaning: own(90), service: own(20), tax: own(25) }, rnd() < .25 ? { nightly: int(0, 300), cityTax: int(0, 4) } : { byPeople: by, cityTaxNight: own(8) }); }
  if (c === 'food') s.service = pick([0, 10, 12.5]);
  return s;
}
function trip() {
  return { id: id(), name: pick(['Europe', 'Tokyo', 'Home']), people: int(1, 7), days: int(1, 30), currency: pick(COINS), created: 1.7e12, updated: 1.7e12, rateMode: pick(['live', 'live', 'manual']), manualRate: own(5000), cashVia: pick(['local', 'usd']), cashRate: own(5000), usdRate: own(4500), usdThere: own(20),
    sections: Object.fromEntries(D.CATEGORIES.map((c) => { const s = section(c.id); for (const k of Object.keys(s)) if (k !== 'items' && rnd() < .05) delete s[k]; return [c.id, s]; })) };
}
const made = () => { const trips = Array.from({ length: int(1, 3) }, trip); return { app: 'trip-planner', version: 1, settings: { home: pick(['COP', 'COP', 'USD', 'EUR']), cardFee: pick([0, 2, 3.5]), display: pick(['home', 'trip']) }, trips, activeId: pick(trips).id }; };
const rate = (a, b) => (a === b ? 1 : (D.SEED_RATES.table[a] || NaN) / (D.SEED_RATES.table[b] || NaN)), nul = (x) => (x == null || !isFinite(x) ? null : x);
function figures(t, set) {
  const r = M.compute(t, set, rate), a = M.actuals(t, r), cats = D.CATEGORIES.map((c) => c.id), again = (o) => M.compute(Object.assign({}, t, o), set, rate);
  return { total: [r.totalHome, r.perPerson, r.perDay, a.budgetHome, a.spentHome, again({ days: t.days + 1 }).totalHome, again({ people: t.people + 1 }).totalHome].map(nul),
    cash: [nul(r.cash.market), nul(r.cash.rate)], set: r.cash.set, usd: r.cash.route === 'usd',
    sections: cats.map((c) => { const s = r.sections[c]; return { cur: s.cur, v: [s.subtotal, s.fee, s.unit, s.home, s.cashRate].map(nul), rows: s.rows.map((x) => [x.key, nul(x.amount), !!x.est]) }; }),
    spent: cats.map((c) => { const s = a.sections[c]; return { v: [s.budget, s.spent, s.spentHome].map(nul), lines: s.lines.map((l) => [l.key, l.name, nul(l.budget), nul(l.spent), l.entries.length, l.kind === 'extra', !!l.lost]) }; }),
    payments: r.payments.map((p) => [p.pay === 'cash', p.cur, p.via === 'usd', nul(p.amount)]),
    nights: [1, 2, 3, 4, 5, 6, 7, 8, 9].map((k) => { const x = M.nightlyFor(t.sections.stays, k); return [nul(x.price), !!x.est]; }) };
}
const [,, to, backup] = process.argv, states = backup ? [JSON.parse(fs.readFileSync(backup, 'utf8'))] : Array.from({ length: 60 }, made);
fs.writeFileSync(to, JSON.stringify(states.map((state) => { const text = JSON.stringify(state), s = S.peek(text).state; return { state: text, home: s.settings.home, fee: s.settings.cardFee, active: s.trips.findIndex((t) => t.id === s.activeId), trips: s.trips.map((t) => figures(t, s.settings)) }; })));
