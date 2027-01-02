// The Android app (android/) draws its own screens and shows this page's campus behind them. This is all the two say to each other:
// the page sends what is on (ThirtyApp.state) and pictures of buildings (ThirtyApp.picture); the app calls PHONE's functions. In a browser it does nothing.
var PHONE = (function(){
  var A = window.ThirtyApp, root = document.documentElement; if(!A) return { on: false, planning: false, push: function(){}, dressed: function(){}, checked: function(){}, picture: function(){}, free: function(){ return null; } };
  root.classList.add('in-app');
  var gap = { t: 90, b: 420 }, last = '', wait = 0, probe = document.createElement('i'), hexes = {}, CAN = (A.screens ? A.screens() : 'timetable').split(',');   // an older app draws fewer screens itself
    function can(id){ return CAN.indexOf(id) >= 0; }
  function own(id){ return can(id) && (id !== 'bath' || bathMine()) && (!!me || !BY_ID[id].me || (id === 'timetable' && !!seeing)); }
  function hex(c){
    var k = root.getAttribute('data-look') + c; if(hexes[k]) return hexes[k];
    if(!probe.parentNode){ probe.hidden = true; document.body.appendChild(probe); } probe.style.color = ''; probe.style.color = c;
    var m = (getComputedStyle(probe).color.match(/[\d.]+/g) || [138, 144, 168]).map(Number); return (hexes[k] = '#' + m.slice(0, 3).map(function(v){ return ('0' + Math.round(v).toString(16)).slice(-2); }).join(''));
  }
  function lines(p){ var c = p.cloneNode(true); c.querySelectorAll('br').forEach(function(b){ b.replaceWith('\n'); }); return c.textContent; }
  function buttons(){ return Array.prototype.slice.call($('nowText').querySelectorAll('.btn, a')); }
  function row(it, t, today){
    var st = !today ? '' : it.eMin <= t ? 'past' : it.sMin <= t ? 'on' : '', at = viewOf(it.venue), k = noteKey(it, view.iso), el = document.createElement('i'); el.innerHTML = it.venue ? ven(it.venue) : '';
    return { k: k, s: it.sMin, e: it.eMin, title: coded(it).t, who: [coded(it).n, whoTeaches(it)].filter(Boolean).join('\n'), where: el.textContent || (it.subject && TT && !D.debug ? 'Room not given yet' : ''), desc: roomDesc(it.venue), moved: it.venueMovedFrom || '', guess: (guessOf(it, openId === 'timetable' && seeing || me) || {}).text || '', tag: (guessOf(it, openId === 'timetable' && seeing || me) || {}).tag || '', c: hex(it.color), st: st, note: notes().c[k] || '', link: meetOf(it), pic: at ? viewKey(at, st === 'on' ? Math.floor(t / 15) * 15 : (it.sMin + it.eMin) / 2).k : '' };
  }
  // What the phone's menu holds, and what a tablet's does: there is room there for the ones marked wide.
  function tilesFor(big){ return APPS.filter(function(a){ return !shut(a) && (!a.off && (a.id !== 'buses' || can('buses')) || a.id === 'findtime' && !can('buses') || big && a.wide); }).map(function(a){ return { id: a.id, name: a.name, c: a.c, badge: a.badge && (me || !a.me) ? a.badge() : '' }; }); }
  function state(){
    var t = nowT(), today = view.iso === E.todayISO() || !!(D.debug && view.t != null), other = openId === 'timetable' && seeing, day = function(iso){ return !other ? timed(iso) : needsLive(iso) ? [] : E.studentDay(other, iso).items.filter(function(i){ return i.sMin != null; }); }, l = day(view.iso), h = $('nowText').querySelector('h2'), off = (E.isoToDate(view.iso).getDay() + 6) % 7, wx = $('wx').cloneNode(true), wind = wx.querySelector('span'), w = [], x = me && !other && !l.length && nextDayWith(), ctx = E.dayContext(view.iso), sent = GAME.on() ? 'game' : $('calPop').open || (setup && !can('ask')) ? 'web' : openId ? (own(openId) ? openId : 'web') : 'home';
    if(wind) wind.remove();
    for(var i = 0; i < 7; i++){ var iso = E.addDaysISO(view.iso, i - off); w.push({ iso: iso, n: +iso.slice(8), today: iso === E.todayISO(), c: day(iso).slice(0, 8).map(function(q){ return hex(q.color); }) }); }
    var un = unread(); return { alarm: alarms(), news: un ? { h: un.h, by: byName(un) + (un.to === 'all' ? '' : ', to ' + un.to) } : null, screen: sent, ready: !!map3, me: me ? me.entry : '', google: NATIVE.account(), settling: settling, done: asked1 && !setup, phone: NATIVE.phoneOut(NATIVE.phone()) || (NATIVE.account() ? 'Not added' : ''), askTel: !!NATIVE.account() && !NATIVE.phone() && !NATIVE.noPhone(), hello: $('hello').textContent, t: t, from: FROM, to: TO, clock: T(t), iso: view.iso, today: E.todayISO(), day: longDay(view.iso), dayName: $('dayName').textContent, live: isLive(), up: lit ? !!lit.up : true, dark: root.getAttribute('data-look') === 'dark', sky: lit ? lit.sky : [], wx: $('wx').hidden ? '' : wx.textContent.trim(), wind: wind ? wind.textContent : '',
      title: h ? h.textContent : '', lines: Array.prototype.map.call($('nowText').querySelectorAll('p:not(:has(a))'), lines), acts: buttons().map(function(b){ return b.getAttribute('data-word') || b.textContent; }),
      whose: other ? nameOf(other) : '', deep: !!openId && trail.length > 0,
      items: l.map(function(i){ var r = row(i, t, today); if(other) r.note = ''; return r; }), week: w, wait: (me || other) && needsLive(view.iso) ? (live === 'fail' ? 'Can\'t check for live changes right now, so the timetable stays hidden. Check your connection.' : 'Checking for live changes\u2026') : '', saved: [D.draft && openId === 'timetable' ? D.draft.badge + ', only for the team.' + (clashesOf(other || me).length ? ' It has ' + clashesOf(other || me).length + ' of ' + (other ? 'their' : 'your') + ' classes clashing: see Team.' : '') : '', openId === 'timetable' && !other ? me && !me.hsElective && D.electives.length && !D.draft ? 'Once you have your elective on AIMS, pick it in Settings.' : '' : '', live === 'saved' ? savedLine() : ''].filter(Boolean).join(' '),
      rest: me && !other && !l.length ? viewKey(restView().id, restView().t).k : '', note: [ctx.note ? ctx.note.replace(/ \u2014 no class.*$/, '') : '', live === 'saved' && l.length ? savedLine() : ''].filter(Boolean).join('. '), empty: !TT ? NO_TT : x ? 'Next is ' + x.items[0].title + ', ' + longDay(x.iso) + ' at ' + T(x.items[0].sMin) + '.' : '', next: x ? x.iso : '', free: TT || !D.dates ? [] : D.dates.map(leaf), pane: openId && PANES[openId] && own(openId) ? { id: openId, d: PANES[openId]() } : null, ask: asking(),
      tiles: tilesFor(false), wide: tilesFor(true), names: namesOn, rep: !!TT && isRep(), room: $('roomBtn').hidden ? '' : $('roomBtn').textContent };
  }
  // Pictures of buildings the screens ask for, two at a time and never in the way of something moving.
  var need = {}, shooting = 0;
  function pic(id, t, iso){ if(!map3 || (!places[id] && !VIEWS[id])) return ''; var v = viewKey(id, t, iso); if(!(v.k in seen)) need[v.k] = { k: v.k, id: id, t: t, iso: iso, sky: v.sky }; return v.k; }
  // A face goes to the app as a picture too: the photo if there is one, a portrait of their character if not.
  var gave = {};
  function face(e){
    var u = photoOf(e), b = portrait(e); if(!drawn_(b)){ if(!u) return ''; b = ''; } var k = 'face|' + e + '|' + (u || b.length + b.slice(-60)); if(gave[k]) return k; gave[k] = 1;
    if(!u) A.picture(k, b); else fetch(u, { referrerPolicy: 'no-referrer' }).then(function(r){ if(!r.ok) throw 0; return r.blob(); }).then(function(x){ var f = new FileReader(); f.onload = function(){ A.picture(k, f.result); }; f.readAsDataURL(x); }).catch(function(){ if(b) A.picture(k, b); delete gave[k]; });
    return k;
  }
  function shoot(){ if(shooting || !Object.keys(need).length) return; shooting = setTimeout(function(){ shooting = 0; var l = Object.keys(need).slice(0, 2).map(function(k){ return need[k]; }); l.forEach(function(n){ delete need[n.k]; }); if(!openId) return void (need = {}); shootViews(l, map3.graphics.state() === 'on'); shoot(); }, 420); }
  function place(v){ if(!v) return ''; var el = document.createElement('i'); el.innerHTML = ven(v); return el.textContent; }
  function wait_(){ return live === 'fail' ? 'Can\'t check for live changes right now. Check your connection.' : 'Checking for live changes\u2026'; }
  // What each of the app's own screens needs, worked out by the same functions that draw the page's.
  var PANES = {
    mess: function(){
      var m = menuFor(view.iso), wd = E.weekdayNameOf(view.iso), last = D.mess.menus[D.mess.menus.length - 1], t = nowT(), today = view.iso === E.todayISO(), w = E.mealWindows(view.iso), id = map3 ? mess() : '', next = false;
      lookForHours(true); return { times: onTeam() && can('hours') ? { t: E.nowMinutes(), busy: hoursBusy, say: hoursErr, all: openSpots(true) } : null, iso: view.iso, name: id && places[id] ? places[id][6] : '', text: m ? (m.assumed && m.note ? lines(Object.assign(document.createElement('p'), { innerHTML: m.note })) : '') : !onTeam() ? '' : 'There is no menu for this day yet, so these are only the timings. ' + (last && view.iso > last.validTo ? 'The last menu ran until ' + longDay(last.validTo).replace(/^\w+,? /, '') + '. If you have the new one, send it in the group.' : 'If you have the new menu, send it in the group.'),
        meals: w.map(function(x){ var st = !today ? '' : t >= x.e ? 'past' : t >= x.s ? 'on' : next ? '' : (next = true, 'next'); return { name: x.label[0].toUpperCase() + x.label.slice(1), s: x.s, e: x.e, st: st, food: m ? m[x.label][wd] || [] : [], pic: id && st !== 'past' ? pic(id, st === 'on' ? Math.floor(t / 15) * 15 : Math.round((x.s + x.e) / 2)) : '' }; }), shown: !!me && S.messItemsOn(), eats: map3 ? eats().map(function(x){ return { id: x.id, name: x.name, near: x.near, say: spotSay(x), hours: foodSay(x.id), c: SIGN[x.id] || '#4a3f9a', menu: x.menu ? Object.assign({ say: menuSeen(D.outlets[x.id]) }, D.outlets[x.id]) : null, pic: pic(x.id, Math.floor(t / 15) * 15) }; }) : [] };
    },
    buses: busPane,
    exams: function(){
      var today = E.todayISO(), one = function(x){ var at = viewOf(x.it.venue); return { iso: x.iso, title: x.it.title, s: x.it.sMin == null ? -1 : x.it.sMin, e: x.it.eMin == null ? -1 : x.it.eMin, where: place(x.it.venue), note: /^Venue TBC/.test(x.it.venue || '') && x.iso >= today ? NO_HALL : '', c: hex(x.it.color || '#ea3f2e'), in: daysTo(x.iso), pic: x.iso >= today && at ? pic(at, x.it.sMin == null ? 720 : x.it.sMin, x.iso) : '' }; }, all = exams();
      return { up: all.filter(function(x){ return x.iso >= today; }).map(one), past: all.filter(function(x){ return x.iso < today; }).reverse().map(one), dates: (D.dates || []).filter(function(d){ return d.exam; }).map(leaf) };
    },
    attendance: function(){
      if(!TT) return { text: NO_TT + ' Classes start on ' + longDay(D.calendar.classesStart) + ', and you can mark them here once it is.' };
      if(live !== 'ok' && live !== 'saved') return { text: wait_() };
      var all = sessions(), m = marks(), saw = autos(), today = E.todayISO(), by = {}, days = []; all.forEach(function(s){ (by[s.iso] = by[s.iso] || []).push(s); });
      if(!att.iso){ var past = Object.keys(by).filter(function(d){ return d <= today; }); att.iso = past[past.length - 1] || all[0].iso; att.month = att.iso.slice(0, 7); }
      for(var d = att.month + '-01'; d.slice(0, 7) === att.month; d = E.addDaysISO(d, 1)) days.push((by[d] || []).map(function(s){ return m[s.key] || '-'; }).join(''));
      var l = attendance(all, m, today, E.nowMinutes()), colour = {}; all.forEach(function(s){ colour[s.code] = colour[s.code] || hex((E.studentDay(me, s.iso).items.filter(function(i){ return i.sMin === s.s; })[0] || {}).color || '#8a90a8'); });
      return { sync: marksSay(), month: att.month, first: D.calendar.classesStart.slice(0, 7), last: D.calendar.classesEnd.slice(0, 7), days: days, iso: att.iso, today: today, long: longDay(att.iso), undo: !!undo, unmarked: l.reduce(function(n, c){ return n + c.unmarked; }, 0) - all.filter(function(s){ return !m[s.key] && (saw[s.key] || {}).v === 'n'; }).length,
        day: (by[att.iso] || []).map(function(s){ return { k: s.key, title: s.name.t, course: s.name.n, s: s.s, where: place(s.venue), ahead: att.iso > today, v: m[s.key] || '', by: autoSays(saw[s.key], m[s.key]), c: colour[s.code] }; }),
        courses: l.map(function(c){ var ok = c.canMiss >= 0; return { name: c.code, course: courseTitle(c.code), kinds: c.kinds.map(function(k){ return { name: k.name, say: tally(k) }; }), c: colour[c.code], a: c.a, m: c.m, un: c.unmarked, ahead: c.ahead, total: c.total, ok: ok, say: !c.ahead ? (ok ? (c.unmarked ? 'Fine if you attended the rest' : 'Above 75%') : 'Below 75%') : ok ? (c.canMiss ? 'Can miss ' + Math.min(c.canMiss, c.ahead + c.unmarked) + ' more' : 'Can\'t miss any more') : '75% is out of reach' }; }) };
    },
    squads: function(){
      var all = S.loadGroups(), g = squad(), o = { list: all.map(function(x){ return { id: x.id, name: x.name, n: x.members.length, own: ownSquad(x), shared: !!x.sh, by: madeBy(x) }; }), cur: g ? g.id : '', iso: view.iso, t: nowT(), text: '', members: [], notes: [], free: [], day: [] }; if(!g) return o;
      var names = S.groupShortNames(g.members), P = squadPlan(g), tl = P.tl, who = function(l){ return l.length === g.members.length && l.length > 1 ? 'Everyone' : l.map(function(e){ return names[e]; }).join(', '); };
      o.text = !TT ? NO_TT + ' The squad\'s day shows here once it is.' : tl ? '' : wait_(); o.members = P.people.map(function(p){ return { e: p.e, name: p.name, face: face(p.e), busy: p.busy.map(function(b){ return { s: b.s, e: b.e, c: hex(b.color), title: b.title.replace(/^[A-Z]{2,3}\d{3} \u2014 /, ''), code: codeOf(b), where: place(b.venue) }; }) }; });
      if(tl){ o.notes = tl.untimed.map(function(r){ return r.title + ' has no time yet'; }).concat(tl.notes); o.free = tl.together;
        o.day = tl.timeline.map(function(x){ return { s: x.sMin, rows: x.rows.map(function(r){ return { title: r.title, who: who(r.who), where: place(r.venue), e: r.eMin, c: hex(r.color || '#8a90a8') }; }), free: x.free.length && x.free.length < g.members.length ? who(x.free) : '' }; }).concat(tl.untimed.map(function(r){ return { s: -1, rows: [{ title: r.title, who: who(r.who), where: r.t || place(r.venue), e: -1, c: '#8a90a8' }], free: '' }; })); }
      return o;
    },
    map: function(){
      if(!map3) return { all: [], from: '', to: '', far: '', say: '' }; if(!walk.a) walk.a = hostel() || '';
      var m = walkFar(), a = walkEnd(walk.a), b = walkEnd(walk.b);
      return { all: Object.keys(places).map(function(k){ return { id: k, name: places[k][0], also: places[k][6] || '', kind: SORT[k] || 'Around campus' }; }).sort(function(x, y){ return x.name < y.name ? -1 : 1; }), from: a ? a[0] : '', to: b ? b[0] : '', a: walk.a, b: walk.b,
        far: !a || !b ? '' : walk.a === walk.b ? 'You\'re starting there' : m == null ? 'I can\'t find a path between those two' : farWords(m), ok: m != null, here: !!here, say: hereSay };
    },
    settings: function(){
      var x = S.settings;
      return { look: load(LOOK, 'sun'), full: me ? nameOf(me) : '', alias: me ? S.currentNameAliases[me.entry] || '' : '', first: me ? S.titleCaseFirstName(me.name) : '', face: me ? face(me.entry) : '', skin: map3 ? (mySkin() ? 'Change' : 'Make one') : '', hostel: hostel() ? places[hostel()][6] : '', hostelPic: hostel() ? pic(hostel(), Math.floor(nowT() / 15) * 15) : '', messPic: map3 ? pic(mess(), Math.floor(nowT() / 15) * 15) : '', night: (function(){ var n = night(); return { bed: clockAt(n.bed), up: clockAt(n.up), eat: clockAt(n.eat), parts: n.parts }; })(), mess: map3 ? mess() : '', messes: map3 ? MESSES.map(function(m){ return { id: m, name: places[m][6].replace(' Mess', '') }; }) : [], gfx: map3 ? load(GFX, 'auto') : '', gfxNote: gfxNote(),
        elective: me && me.pickedElective ? me.hsElective : '', electives: me && (me.pickedElective || !me.hsElective && !D.draft) ? D.electives.map(function(e){ return e.code; }) : [], electiveCards: D.electives.map(function(x, i){ return { code: x.code, title: x.title, who: [x.instructor, electiveRoom(x)].filter(Boolean).join(' \u00b7 '), c: EL_C[i % EL_C.length] }; }), focus: openArg, meals: !!me && S.messItemsOn(), arrive: x.arrive, prep: x.prep, buffer: x.buffer, sleep: x.sleepTarget, winddown: x.winddown, about: ABOUT };
    }
  };
  /* ---- a group of students, picked for Spectate and Find a time together ---- */
  var ops = [], was = [], kept = {}, len = { dur: 60, days: 14, all: false };
  function once(id, key, make){ key = E.overlayVersion() + '|' + key; if(!kept[id] || kept[id].key !== key) kept[id] = { key: key, v: make() }; return kept[id].v; }   // worked out again only when what it is about changes
  function chosen(){ return once('sel', JSON.stringify(ops), function(){ return E.evalSelection(ops, null); }); }
  function distinct(l){ var had = {}; return l.filter(function(u){ var k = u.idxs.join(); return u.idxs.length && !had[k] && (had[k] = 1); }).map(function(u){ return { id: u.id, name: u.label, n: u.idxs.length }; }); }
  function whoIs(){
    return once('who', JSON.stringify(ops), function(){
      var x = chosen(), m = E.maskOf(x), on = [], part = [];
      if(x.length) E.UNITS.forEach(function(u){ var n = 0; u.idxs.forEach(function(i){ if(m[i]) n++; }); if(n && n === u.idxs.length) on.push(u.id); else if(n) part.push(u.id); });
      return { n: x.length, name: x.length ? E.describe(x, null).join(' + ') : '', on: on, part: part, undo: was.length > 0, more: x.length ? distinct(E.supersetsOf(x, null)).slice(0, 5) : [], less: x.length ? distinct(E.subsetsOf(x, null)).slice(0, 14) : [] };
    });
  }
  function sets(){
    var by = function(l){ return E.UNITS.filter(function(u){ return u.level === l; }); }, fam = {}, put = function(t, h, l){ return { title: t, hint: h, all: l.filter(function(u){ return u.idxs.length; }).map(function(u){ return { id: u.id, name: u.label, sub: u.level === 'branch' || u.level === 'atom' ? '' : u.sub || '', n: u.idxs.length }; }) }; };
    E.KINDS.forEach(function(k){ (fam[k.family] = fam[k.family] || []).push(k); });
    return [put('', '', [E.UNIT_BY_ID.all]), put('Divisions', '', by('division')), put('Groups', 'Some are shared by two branches', by('group')), put('Branches', '', by('branch')), put('One branch of a shared group', '', by('bgroup'))].concat(Object.keys(fam).map(function(f){ return put(f, '', fam[f]); }), [put('Smallest blocks', 'As finely as the timetable splits students', E.ATOMS)]).filter(function(x){ return x.all.length; });
  }
  function names(l){ var s = l.join(' + '); return s === 'everyone selected' ? 'Everyone' : s; }
  function line(r, many){ var i = r.item; return { title: i.title, code: i.code && i.code !== i.title && String(i.title).indexOf(i.code) !== 0 ? i.code : '', who: many ? names(r.label) : '', where: i.sMin == null && i.rawTime ? i.rawTime : place(i.venue), e: i.eMin == null ? -1 : i.eMin, c: hex(i.color || '#8a90a8'), moved: i.venueMovedFrom || '', live: i.source === 'overlay', seats: r.seats && r.who.length > 1 ? r.seats.length : 0, room: i.venue ? E.venueNameFor(i.venue) : '' }; }
  function cohort(){ return once('day', view.iso + JSON.stringify(ops), function(){ return E.cohortDay(chosen(), view.iso); }); }
  PANES.spectate = function(){
    if(!TT) return { text: NO_TT + ' ' + WAITS.day }; var x = chosen(), o = { text: '', who: whoIs() }; if(!x.length) return o; if(needsLive(view.iso)) return o.text = wait_(), o;
    return Object.assign(o, once('spectate', view.iso + JSON.stringify(ops), function(){
      var d = cohort(), c = E.contactsFor(x), many = x.length > 1, of = function(b){ return E.bshort(b.branch) + (b.group ? '/' + b.group : ''); };
      var off = (E.isoToDate(view.iso).getDay() + 6) % 7, week = [0, 1, 2, 3, 4, 5, 6].map(function(k){ var iso = E.addDaysISO(view.iso, k - off), had = {}, l = []; E.cohortDay(x, iso).timeline.forEach(function(s){ s.rows.forEach(function(r){ var q = s.sMin + r.item.subject; if(!had[q]) had[q] = l.push(hex(r.item.color || '#8a90a8')); }); }); return { iso: iso, n: +iso.slice(8), today: iso === E.todayISO(), c: l.slice(0, 8) }; });
      return { notes: d.notes.map(function(n){ return /^[a-z]/.test(n) ? 'This day ' + n + '.' : n.replace(/ \u2014 no class(es)?$/, ': no classes.'); }), week: week, key: view.iso + JSON.stringify(ops), many: many, free: d.together, contacts: [c.brs.length && c.brs.length <= 8 ? 'Branch reps: ' + c.brs.map(function(b){ return b.reps.map(function(r){ return r.name; }).join(', ') + ' (' + of(b) + ')'; }).join(', ') : '', c.verifiers.length && c.verifiers.length <= 6 ? 'Timetable checked by ' + c.verifiers.map(function(v){ return v.name + ' (' + of(v) + ')'; }).join(', ') : ''].filter(Boolean),
        day: d.timeline.map(function(s){ return { s: s.sMin, rows: s.rows.map(function(r){ return line(r, many); }), free: s.free.length && s.free.length < x.length ? names(s.freeLabel) + ' (' + s.free.length + ')' : '' }; }).concat(d.untimed.length ? [{ s: -1, rows: d.untimed.map(function(r){ return line(r, many); }), free: '' }] : []) };
    }));
  };
  function from(){ return D.debug ? view.iso : E.todayISO(); }
  function busyIn(l, iso, a, b){ return l.reduce(function(n, s){ return n + (E.overlaps(E.busyIntervals(s, iso), a, b) ? 1 : 0); }, 0); }
  PANES.findtime = function(){
    if(!TT) return { text: NO_TT + ' ' + WAITS.time }; var x = chosen(), o = { text: '', who: whoIs(), dur: len.dur, days: len.days, all: len.all }; if(!x.length) return o; if(needsLive(from())) return o.text = wait_(), o;
    var now = D.debug ? 0 : Math.ceil(E.nowMinutes() / 15) * 15;
    return Object.assign(o, once('time', from() + now + JSON.stringify([ops, len]), function(){
      var l = x.map(function(i){ return E.ROSTER[i]; }), days = [], meal = function(iso, a, b){ return E.mealWindows(iso).some(function(w){ return Math.max(w.s, a) < Math.min(w.e, b); }); }; for(var i = 0; i < len.days; i++) days.push(E.addDaysISO(from(), i));
      var r = E.findSlots(l, days, len.dur, 480, 1260, 15).filter(function(s){ return s.iso !== from() || s.ws >= now; }); r.forEach(function(s){ s.meal = meal(s.iso, s.ws, s.we) ? 1 : 0; });
      r.sort(function(a, b){ return (b.pct - a.pct) || (a.meal - b.meal) || (a.iso < b.iso ? -1 : a.iso > b.iso ? 1 : a.ws - b.ws); }); if(len.all) r = r.filter(function(s){ return s.free === s.total; });
      return { h0: E.HOUR_START, strip: days.map(function(iso){ var v = [], m = []; for(var h = E.HOUR_START; h < E.HOUR_END; h++){ v.push(Math.round(busyIn(l, iso, h * 60, h * 60 + 60) / l.length * 100)); m.push(E.mealTagForHour(iso, h) ? 1 : 0); } return { iso: iso, day: shortDay(iso), v: v, m: m }; }),
        slots: E.diversifySlots(r, 10, 2).map(function(s){ return { iso: s.iso, day: longDay(s.iso), s: s.ws, e: s.we, free: s.free, of: s.total }; }),
        best: days.filter(function(iso){ return !l.some(function(s){ return E.busyIntervals(s, iso).length; }); }).map(function(iso){ var c = D.calendar; return { day: longDay(iso), why: (c.holidays && c.holidays[iso]) || (c.noClassDays && c.noClassDays[iso]) || 'Nothing scheduled' }; }) };
    }));
  };
  PANES.rooms = function(){
    if(!TT) return { text: NO_TT + ' ' + WAITS.rooms }; var today = E.todayISO();
    return { text: '', wait: needsLive(view.iso) ? wait_() : '', q: openArg, pics: ['lhc', 'lhc1', 'sab', 'saba', 'cse', 'ee', 'me', 'chem', 'senate'].map(function(id){ return pic(id, Math.floor(nowT() / 15) * 15); }), halls: !S.selfStudyIsActive() ? null : { till: shortDay(D.selfStudy.validTo), all: D.selfStudy.rooms.map(function(r){ var st = S.roomStatusNow(r); return { name: r.name, open: st.open, say: (st.open ? 'Open' : 'Closed') + (st.changeAt ? (st.open ? ' till ' : ', opens ') + st.changeAt : ''), week: [0, 1, 2, 3, 4, 5, 6].map(function(k){ var d = E.addDaysISO(today, k); return { day: k ? shortDay(d) : 'Today', say: S.formatDaySegments(S.dayWindowSegments(r, d)) }; }) }; }) },
      all: once('rooms', view.iso, function(){ return E.ALL_VENUES.map(function(v){ var at = placeOf(v.name); return { k: v.key, name: v.name, sub: [hallName(v.name) && 'Also called ' + hallName(v.name), v.desc || place(v.name).slice(v.name.length).replace(/[()]/g, '').trim()].filter(Boolean).join(', '), at: at && places[at] ? at : '', b: blocks(v.key, view.iso) }; }).sort(function(a, b){ return a.name.localeCompare(b.name, 'en', { numeric: true }); }); }) };
  };
  function blocks(k, iso){ return E.venueBlocks(k, iso).map(function(b){ return { s: b.s, e: b.e, l: b.bookings.map(function(x){ return { s: x.s, e: x.e, code: x.code, title: x.title !== x.code ? x.title : '', who: x.who, moved: x.movedFrom || '' }; }) }; }); }
  function inDays(iso){ var d = daysTo(iso); return d === 0 ? 'today' : d === 1 ? 'tomorrow' : shortDay(iso); }
  function nextOf(c){ var x = E.nextCourseSession(c.code, E.todayISO(), E.nowMinutes(), 14), s = x && x.session; return { on: !!x && x.ongoing, say: !x ? 'Nothing in the next two weeks' + (c.floated ? '' : ', not running this semester') : (x.ongoing ? 'On now till ' + T(s.e) : 'Next ' + inDays(x.iso) + ' at ' + T(s.s)) + (s.venue ? ', ' + place(s.venue) : ''), key: !x ? 1e9 : x.ongoing ? -1 : daysTo(x.iso) * 1440 + s.s }; }
  function by(c){ return (c.instructor || '').split(' | ').map(function(n){ return n === n.toUpperCase() ? E.titleCase(n) : n; }).join(', '); }
  PANES.courses = function(){
    if(!TT) return { text: NO_TT + ' ' + WAITS.courses }; var at = E.COURSE_BY_CODE[openArg.toUpperCase()], when = E.todayISO() + Math.floor(E.nowMinutes() / 10), tag = function(c){ return c.fresher && c.other ? '2026 and others' : c.fresher ? '2026 batch' : 'Other batches'; }, c_ = function(c){ return hex(E.subjectColor(c.code)); };
    if(!at) return { text: '', at: '', all: once('courses', when, function(){ return E.COURSES.map(function(c){ var n = nextOf(c); return { code: c.code, title: c.title || '', by: by(c), tag: tag(c), fresh: c.fresher, on: n.on, say: n.say, key: n.key, c: c_(c) }; }).sort(function(a, b){ return a.key - b.key || (a.code < b.code ? -1 : 1); }); }) };
    return once('course', at.code + when, function(){
      var n = nextOf(at), days = []; for(var i = 0; i < 7; i++){ var iso = E.addDaysISO(E.todayISO(), i), l = E.courseSessions(at.code, iso); if(l.length) days.push({ day: i ? longDay(iso) : 'Today', iso: iso, l: l.map(function(s){ return { s: s.s, e: s.e == null ? s.s + 50 : s.e, title: s.title && s.title !== at.title ? s.title : '', where: s.venue ? place(s.venue) : '', room: s.venue ? E.venueNameFor(s.venue.split(',')[0]) : '', who: s.label || '', tag: s.source === 'override' ? 'One-off' : s.source === 'overlay' ? 'Live change' : '', moved: s.movedFrom || '', note: s.note || '' }; }) }); }
      return { text: '', at: at.code, title: at.title || '', by: by(at), n: at.students || 0, tag: tag(at), c: c_(at), on: n.on, say: n.say, takers: at.fresher ? E.courseTakers(at.code).length : 0, days: days, week: E.courseWeekPattern(at.code).map(function(p){ return { day: p.wd.slice(0, 3), s: p.s, kind: p.kind, where: p.venues.slice(0, 3).join(', ') + (p.venues.length > 3 ? ' and ' + (p.venues.length - 3) + ' more' : '') }; }) };
    });
  };
  var telFail = '';
  PANES.person = function(){
    var e = openArg.toUpperCase(), s = D.roster[e], o = { e: e, name: '', say: '', facts: [], squads: [], people: [], see: '' }, one = function(x){ return { e: x, name: D.roster[x] ? nameOf(D.roster[x]) : x }; }, fact = function(k, v, l){ if(v || (l && l.length)) o.facts.push({ k: k, v: v || '', l: l || [] }); };
    if(!s){
      var of = Object.keys(D.roster).map(function(k){ return D.roster[k]; }).filter(function(x){ return x.mentorEntry === e; }); if(!of.length){ o.say = 'No one here has that entry number.'; return o; }
      o.name = E.titleCase(of[0].mentor); o.say = 'Mentor of ' + of.length + (of.length === 1 ? ' student' : ' students') + ' in the 2026 batch'; fact('Entry number', e); fact('Branch', S.branchNameFromEntry(e)); o.people = of.map(function(x){ return one(x.entry); }); return o;
    }
    var roles = S.personRolesFor(e), did_ = S.contributionSummaryFor(e), v = S.verifierForStudent(s), br = S.brsForStudent(s), t = nowT(), head = S.personCardHeading(roles).replace(/^\W+/, ''), on = !TT || needsLive(view.iso) ? null : E.studentDay(s, view.iso).items.filter(function(i){ return i.sMin != null && t >= i.sMin && t < i.eMin; })[0];
    o.name = nameOf(s); o.say = [head === 'Student' ? '' : head, did_].filter(Boolean).map(function(x){ return x + '.'; }).join(' '); o.see = s === me ? 'your' : 'their';
    if(TT && !needsLive(view.iso)) fact(isLive() ? 'Right now' : shortDay(view.iso) + ', ' + T(t), on ? on.title + (on.venue ? ', ' + place(on.venue) : '') + ' until ' + T(on.eMin) : 'Free');
    if(NATIVE.account()){   // looked up when their page opens, then the page is said again
      var tel = NATIVE.numberOf(e); if(tel == null && telFail !== e) NATIVE.phoneOf(e).then(push, function(x){ console.warn('phone', x.code || x); telFail = e; push(); });
      fact('Phone number, not verified', tel ? NATIVE.phoneOut(tel) : tel === '' ? 'Not added yet' : telFail === e ? 'Couldn\'t load it. Check your connection' : 'Loading\u2026'); if(tel) o.facts[o.facts.length - 1].tel = tel; else if(telFail === e) telFail = '';
    }
    fact('Entry number', s.entry); fact('Branch', D.branchNames[s.branch] || s.branch); fact('Group', [s.academicGroup, s.division].filter(Boolean).join(', ')); fact(br.length > 1 ? 'Branch reps' : 'Branch rep', '', br.map(function(b){ return one(b.entry); }));
    if(s.mentorEntry) fact('Mentor', '', [{ e: s.mentorEntry, name: E.titleCase(s.mentor) }]); if(v) fact('Timetable checked by', '', [one(v)]);
    var c = personCard(e); c.pic = pic(c.view, c.t); c.face = face(e); c.peeps.forEach(function(p){ p.face = face(p.e); }); c.days.forEach(function(d){ d.b.forEach(function(b){ b.c = hex(b.c); }); }); c.tel = NATIVE.account() ? NATIVE.numberOf(e) || '' : ''; c.telOut = c.tel && NATIVE.phoneOut(c.tel); c.telSay = !NATIVE.account() || c.tel ? '' : (o.facts.filter(function(f){ return /^Phone/.test(f.k); })[0] || {}).v || ''; c.first = callName(s.name); c.fig = FIG;
    o.card = c; o.fig = FIG; o.squads = S.loadGroups().map(function(q){ return { id: q.id, name: q.name, on: q.members.indexOf(e) >= 0 }; }); return o;
  };
  PANES.team = function(){ var p = crew(), f = function(x){ return { e: x.e, name: x.name, shirt: x.shirt, cap: x.cap }; };
    return { at: openArg, people: p.map(function(x){ return Object.assign(f(x), { first: x.first, face: x.e ? face(x.e) : '', did: x.did, links: x.links, tag: x.tag, capInk: x.capInk }); }), data: dataCrew().map(function(x){ return Object.assign(f(x), { branch: x.branch, face: x.e ? face(x.e) : '' }); }), fig: FIG, mate: mate, has: !!D.draft, can: !!A.google && !TT, say: teamSay,
      draft: D.draft ? { lead: D.draft.lead, team: D.draft.team, title: D.draft.title, mine: clashesOf(me).map(function(c){ return c.text; }).concat(me && D.draft.noLab.indexOf(me.entry) >= 0 ? ['No CY101 lab lists your entry number'] : []), all: D.draft.clashes.map(function(c){ return { text: c.text, who: c.who.join(', ') }; }), ours: D.draft.rooms.filter(function(r){ return r.ours; }).map(function(r){ return r.text; }), rest: D.draft.rooms.filter(function(r){ return !r.ours; }).map(function(r){ return r.text; }), noLab: D.draft.noLab.map(function(e){ return D.roster[e] ? nameOf(D.roster[e]) : e; }).join(', '), notes: D.draft.notes } : null }; };
  PANES.bath = bathData;
  PANES.hours = function(){ lookForHours(true); return { team: onTeam(), t: E.nowMinutes(), busy: hoursBusy, say: hoursErr, all: openSpots(false) }; };
  PANES.resources = function(){
    var r = NATIVE.res, n = {}, codes = courseList().map(function(c){ return c.code; }), c_ = function(c){ return c ? hex(E.subjectColor(c)) : '#c9d0e4'; }; if(!r.list) return { text: r.fail ? 'Couldn\'t load the links. Check your connection and open this again.' : 'Loading the shared links\u2026', at: openArg };
    r.list.forEach(function(x){ var c = x.course || ''; n[c] = (n[c] || 0) + 1; if(c && codes.indexOf(c) < 0) codes.push(c); }); codes.sort(function(a, b){ return !n[a] - !n[b] || (a < b ? -1 : 1); }); codes.push('');
    var one = function(e){ return { e: D.roster[e] ? e : '', name: D.roster[e] ? nameOf(D.roster[e]) : e }; };
    return { text: '', at: openArg, who: r.user || '', say: resErr, busy: sharing, pick: draft.course, courses: courseList().map(function(c){ return { id: c.code, name: c.code }; }), all: r.list.map(function(x){ var k = kindOf(x.url); return { id: x.id, mine: myLink(x), from: one(x.createdBy), credit: x.credit.map(one), title: x.title, url: x.url, note: x.note || '', course: x.course || '', cname: x.course ? courseTitle(x.course) : '', by: x.createdByName || '', when: x.createdAt && x.createdAt.toDate ? x.createdAt.toDate().toLocaleDateString('en-GB', { day: 'numeric', month: 'short' }) : '', kind: k[0], c: k[1] }; }),
      shelf: codes.map(function(c){ return { id: c || 'general', code: c, name: c || 'General', title: c ? courseTitle(c) : 'Everything else', n: n[c] || 0, c: c_(c) }; }) };
  };
  function leaf(d){ return { iso: d.from, till: d.to || '', text: d.text, exam: !!d.exam, in: daysTo(d.from) }; }
  // Presses one of the page's own buttons, so what it does is written once.
  function tap(a, key){ var w = document.createElement('div'), b = document.createElement('button'); if(key) w.setAttribute('data-key', key); Object.keys(a).forEach(function(k){ b.setAttribute('data-' + k, a[k]); }); w.appendChild(b); $('appBody').appendChild(w); b.click(); w.remove(); push(); }
  function change(id, v, rhythm, min, max){ appChange({ id: id, value: v, min: min, max: max, blur: function(){}, getAttribute: function(){ return rhythm || null; }, hasAttribute: function(){ return false; } }); push(); }
  function asking(){
    var q = question(); if(!q || !can('ask')) return null; if(q.photo){ var pk = 'sit|' + setup.k + setup.f; if(!gave[pk]){ gave[pk] = 1; A.picture(pk, q.photo); } q.photo = pk; } if(!can('setup')) q.all = (q.all || []).map(function(x){ return Object.assign({ pic: '' }, x); }); return q;
  }
  var WHERE = /*__WHERE__*/{};   // outlines of the buildings classes are held in (build/where.py)
  // The classes of the next two weeks, for the app's reminders. Said again whenever they change, and never before the live changes are known.
  var checked = false; setTimeout(function(){ checked = true; push(); }, 10000);   // opened unseen, it first asks whether the timetable itself has a newer version
  var told = "", placed = false, sent = 0;   // placed: the app has said which part of the screen is free, so the camera can start in its place
  function plan(){
    if(!A.plan) return;
    var personal = bathData(), bath = personal && personal.alarm || undefined;
    // The background WebView closes after its first plan.
    if(PHONE.planning && personal && personal.n && (SKY.pending() || !personal.rows.length)) return;
    var from = E.todayISO(), k = [from, me ? me.entry : '', me && me.hsElective, E.overlayVersion(), live, me && JSON.stringify(marks()).length, JSON.stringify(bath), personal && personal.taken].join(); if(k === told || PHONE.planning && !checked) return;
    if(me && TT && live !== 'ok' && live !== 'saved') return; told = k; var all = [], days = [], marked = me ? marks() : {};
    if(me && TT) for(var i = 0; i < 14; i++){ var iso = E.addDaysISO(from, i), at = Date.parse(iso + 'T00:00:00+05:30'); days.push({ d: iso, n: String(E.dayContext(iso).note || '').replace(/ \u2014 no class.*$/, ''), t: iso >= D.calendar.classesStart && iso <= D.calendar.classesEnd }); timed(iso).forEach(function(c){ var r = row(c, 0, false), o = { s: at + r.s * 6e4, e: at + r.e * 6e4, title: r.title, where: r.where, i: String(c.subject || c.title), c: r.c, v: viewOf(c.venue) || '', x: /^(exam|quiz|lab exam|viva)$/i.test(c.category || ''), was: r.moved }, p = placeOf(c.venue); if(p) o.m = p; if(marked[sessionKey(iso, c)]) o.y = 1; if(WHERE[p] && counts(c) && iso >= D.calendar.classesStart && iso <= D.calendar.classesEnd){ o.k = sessionKey(iso, c); o.p = p; } all.push(o); }); }
    // ch: the channels this phone listens to for what is sent at once (Post.kt, build/push.gs)
    A.plan(JSON.stringify({ bath: bath, ch: me ? ['all', 'g-' + me.academicGroup, 'b-' + me.branch, 'c-' + me.branch + '-' + me.academicGroup].filter(function(t){ return !/undefined|null|-$/.test(t); }).map(function(t){ return { t: t }; }) : [], at: live === 'saved' ? savedAt : Date.now(), known: !!TT, me: me ? me.entry : '', el: me && me.hsElective || '', days: days, all: all, where: WHERE }));
  }
  // Classes the phone settled by itself. A mark you made is never changed, and one you change stays changed: each is taken once.
  function take(){
    if(!A.seen || !me || !TT || live !== 'ok' && live !== 'saved') return; var l = JSON.parse(A.seen()).filter(function(x){ return x.me === me.entry; }); if(!l.length) return;
    var m = marks(), all = load(AUTO_KEY, {}), a = all[me.entry] || (all[me.entry] = {}); l.forEach(function(x){ if(x.you){ m[x.k] = x.v; delete a[x.k]; return; } a[x.k] = { v: x.v, n: x.n, own: x.own, place: x.place }; if(x.v === 'a' && !m[x.k]) m[x.k] = 'a'; });
    var by = {}; l.forEach(function(x){ if(!x.you) by[x.k] = 1; }); store(AUTO_KEY, all); saveMarks(m, by); undo = null; A.took(JSON.stringify(l.map(function(x){ return x.k; })));
  }
  // Once the home page has settled, one picture of it: the app opens on that next time, while the campus is being built.
  function cover(){ if(!A.cover) return; if(!map3 || openId || GAME.on() || indoors || setup || !isLive() || document.hidden || map3.running()) return void setTimeout(cover, 4000); var p = map3.still(); if(p) A.cover(!!lit.up, p); }
  setTimeout(cover, 7000);
  function push(){ if(!started || wait) return; wait = setTimeout(function(){ wait = 0; root.classList.toggle('own-screen', !!openId && own(openId)); var s, o; try { if(!PHONE.planning) take(); plan(); o = state(); s = JSON.stringify(o); } catch(e){ return console.warn('app state', e); } if(s !== last){ last = s; A.state(s); if(openId === 'timetable' && o.items.some(function(i){ return i.st !== 'past' && i.pic && !(i.pic in seen); })) renderApp(); shoot(); } }, 30); }
  addEventListener('DOMContentLoaded', function(){ ['game', 'calPop', 'roomBtn', 'wx'].forEach(function(id){ new MutationObserver(push).observe($(id), { attributes: true, attributeFilter: ['hidden', 'open'], childList: true }); }); });
  window.PHONE = {
    open: function(id){ location.hash = id; }, home: function(){ location.hash = ''; },
    back: function(){ if(GAME.on()) GAME.back(); else if($('calPop').open) $('calPop').close(); else if(setup) setSetup('skip'); else if(openId) location.hash = trail[trail.length - 1] || ''; else if(indoors) $('roomBtn').click(); },
    fresh: function(){ lookForNews(true); }, day: function(iso){ toDay(iso); }, now: function(){ view = { iso: E.todayISO(), t: null }; renderAll(); }, time: slideTo, timed: letGo,
    act: function(i){ var b = buttons()[i]; if(b) b.click(); }, note: function(k, v){ saveNote('c', k, v); renderAll(); }, login: function(v){ return !!D.debug && login(v); }, sky: function(){ $('wx').click(); },
    skipNumber: function(){ NATIVE.noPhone(true); push(); },   // the number is optional. Apps before 3.10 wait for `phone` to be filled, so it always is once Google is connected
    number: function(v){ NATIVE.setPhone(v).then(function(){ push(); A.numbered(''); }, function(x){ console.warn('phone', x.code || x); A.numbered(x.code === 'number' ? 'That doesn\'t look like a phone number. Type its 10 digits.' : 'Couldn\'t save it. Check your connection and try again.'); }); },
    noNumber: function(){ NATIVE.dropPhone().then(function(){ push(); A.numbered(''); }, function(x){ console.warn('phone', x.code || x); A.numbered('Couldn\'t remove it. Check your connection and try again.'); }); },
    // Google's proof from the app. The account decides whose schedule this is, so the app is always connected to the one you see.
    google: function(token){
      NATIVE.google(token).then(function(e){ if(!e) return; var known = !!D.roster[e]; if(known && !(me && me.entry === e)) login(e); push(); A.googled(JSON.stringify({ e: e, say: known ? '' : e + ' isn\'t in the 2026 batch list, so there is no timetable to show.' })); })
        .catch(function(x){ console.warn('google', x.code || x); push(); A.googled(JSON.stringify({ e: '', say: x.code === 'auth/not-institute' ? 'That isn\'t your institute account. Choose the one that ends in @iitrpr.ac.in.' : 'Google sign-in didn\'t work. Check your connection and try again.' })); });
    },
    fetchApp: function(){ NATIVE.appFile(function(sha, i, of, b){ A.appPart(sha, i, of, b); }).catch(function(x){ console.warn('app', x.code || x); }); },
    hold: function(on){ if(map3) map3.freeze(on); },
    lost: function(){ gave = {}; seen = {}; last = ''; push(); },   // the app let go of its pictures: whatever the open screen shows is sent again
    tap: tap, pane: function(id){ var d = PANES[id] && own(id) ? PANES[id]() : null; return d; },
    set: function(k, v){
      if(k === 'look') tap({ look: v }); else if(k === 'alias'){ S.setNameAlias(v); hello(); push(); } else if(k === 'mess') change('myMess', v); else if(k === 'elective') tap({ elective: v });
      else if(k === 'gfx'){ change('gfx', v); setTimeout(push, 1500); setTimeout(push, 4000); } else if(k === 'arrive') change('', v, k); else change('', String(v), k, 0, 1e3);
    },
    find: function(q){ var g = squad(); return q.trim() && g ? S.searchRoster(q).filter(function(s){ return g.members.indexOf(s.entry) < 0; }).slice(0, 6).map(function(s){ return { e: s.entry, name: nameOf(s) }; }) : []; },
    squad: function(n){ n = n.trim(); if(!n) return; newSquad(n, [me.entry]); renderAll(); },
    shareSquad: function(){ tap({ act: 'sqshare' }); },
    credit: function(q, have){ return q.trim() ? S.searchRoster(q).filter(function(s){ return have.indexOf(s.entry) < 0 && s.entry !== NATIVE.res.user; }).slice(0, 6).map(function(s){ return { e: s.entry, name: nameOf(s) }; }) : []; },
    share: function(c){ draft.course = c; resErr = ''; location.hash = 'resources/share'; },   // the form, with this course picked
    shareLink: function(o){ draft = o; resErr = ''; shareLink(); push(); },
    bath: bathChange,
    setHours: function(id, text, note, exam){ hoursErr = ''; saveHours(id, text, note, exam); },
    unlink: function(id){ did(NATIVE.remove(id)); },
    unsquad: function(){ var g = squad(); if(!g) return; saveSquads(S.loadGroups().filter(function(x){ return x.id !== g.id; })); sq.id = null; sq.edit = false; renderAll(); },
    change: function(k){ var x = k.split('|'); location.hash = 'br/' + encodeURIComponent([x[0], x[2], x[1]].join('|')); },   // a rep changes one class: BR Tools opens on it
    sets: sets, seek: foundList,
    who: function(op, id){ if(op === 'undo') ops = was.pop() || []; else { was.push(ops.slice()); if(op === 'clear') ops = []; else if(op === 'set') ops = [{ op: 'add', id: id }]; else ops.push({ op: op, id: id }); } push(); return true; },
    span: function(k, v){ len[k] = v; push(); },
    hour: function(iso, h){ var l = chosen().map(function(i){ return E.ROSTER[i]; }), a = h * 60, r = E.ALL_VENUES.filter(function(v){ var st = E.venueStatus(v.key, iso, a); return st.free && (st.until == null || st.until >= a + 60); }); return { day: longDay(iso), free: l.length - busyIn(l, iso, a, a + 60), of: l.length, meal: E.mealTagForHour(iso, h) || '', n: r.length, rooms: r.slice(0, 8).map(function(v){ return v.name; }) }; },
    seats: function(s, i){ var x = s < 0 ? cohort().untimed : (cohort().timeline.filter(function(y){ return y.sMin === s; })[0] || { rows: [] }).rows, r = x[i]; return r && r.seats ? r.seats.map(function(z){ var p = E.ROSTER[z.i]; return { name: E.titleCase(p.name), e: p.entry, room: z.room || '', seat: z.seat || '' }; }).sort(function(a, b){ return a.e < b.e ? -1 : 1; }) : []; },
    week: function(k){ return [1, 2, 3, 4, 5, 6].map(function(i){ var iso = E.addDaysISO(view.iso, i); return { day: shortDay(iso), b: E.venueBlocks(k, iso).map(function(b){ return { s: b.s, e: b.e }; }) }; }); },
    busiest: function(){ var l = []; for(var i = 0; i < 7; i++) l.push(E.addDaysISO(view.iso, i)); return E.venueLoadLeaderboard(l).slice(0, 10).map(function(b){ return { name: b.venue.name, m: b.minutes }; }); },
    rooms: function(name, iso, t){ view = { iso: iso, t: t }; location.hash = 'rooms' + (name ? '/' + encodeURIComponent(name) : ''); route(); moveTime(); push(); },
    takers: function(code){ var l = E.courseTakers(code), id = 'course:' + code, n = E.nextCourseSession(code, E.todayISO(), 0, 14); E.UNIT_BY_ID[id] = { id: id, idxs: l, mask: E.maskOf(l), size: l.length, label: code + ' students' }; was.push(ops); ops = [{ op: 'add', id: id }]; if(n) toDay(n.iso); location.hash = 'spectate'; },
    show: function(id){ if(!places[id]) return; walk.own = false; location.hash = 'map'; route(); window.PHONE.place(id); },
    place: function(id){ var p = places[id]; if(!p){ walk.b = ''; guideKey = ''; if(map3){ map3.glow(null); map3.preview(null); } return push(); } if(map3) map3.glow(id); walk.b = id; sent = Date.now(); if(!showWalkPath()) lookAt(id, 1000, { d: 150 }); showSign(p[0], p[1], map3.roof(p[1], p[2]) + 1, p[2]); push(); },
    from: function(id){ walk.a = id; walk.own = true; showWalkPath(); push(); },
    only: function(kind){ nameOnly = kind ? function(k){ return SORT[k] === kind || k === walk.b; } : null; if(map3 && kind) lookAt(null, 800, WHOLE); else if(map3) map3.redraw(); },
    pick: function(id){ if(id) setSetup('see', id); setSetup(id ? 'go' : 'skip'); push(); },   // apps before 3.2
    setup: function(what, a, b){ setSetup(what, a, b); }, hello: function(on){ hello_(on); },
    game: function(){ GAME.start(); }, stickers: stickers, names: function(){ $('namesBtn').click(); }, room: function(){ $('roomBtn').click(); },
    free: function(t, b){ var flat = root.classList.contains('flat'), first = !placed; root.classList.toggle('flat', innerWidth > innerHeight); placed = true; gap = { t: t, b: b }; if(started && map3 && (!openId || own(openId) || setup)) setup || shown ? lookAt(openPlace(), first ? 0 : 500) : openId === 'map' && places[walk.b] && (Date.now() - sent < 1500 || (innerWidth > innerHeight) !== flat) ? (showWalkPath() || lookAt(walk.b, 900, { d: 150 })) : reframe(first ? 0 : 400); }, again: function(){ last = ''; push(); }
  };
  // Your character in a few poses, for the notifications: sent again only when you look different.
  var wore = '', dressing = 0;
  // Your character on WhatsApp's stickers, one after the other so the phone stays smooth. have: the set the app already keeps, drawn again only when you look different.
  var pasting = false;
  function stickers(have){
    if(pasting) return; if(!map3 || GAME.on()) return A.stickersDone(''); pasting = true; var look = me ? lookOf(me.entry, dressed(me.entry)) : null, l = STICKERS.LIST;
    fetch('/stickers/list.json').then(function(r){ if(!r.ok) throw 0; return r.json(); }).then(function(at){
      var key = at.v + '|' + JSON.stringify(look), n = 0; if(key === have){ pasting = false; return A.stickersDone(key); } A.stickersStart(l.length);
      return (function next(){
        if(n === l.length){ var t = map3.portraits([{ look: look || lookOf('guest', dressed('guest')), h: 2.55, tall: 1.9 }], 48, 48)[0]; A.sticker('tray', t.toDataURL('image/png'), '', ''); pasting = false; return A.stickersDone(key); }
        var p = l[n++]; return STICKERS.make(map3, p, look, at).then(function(u){ A.sticker(p.id, u, p.emo, p.say.join(' ')); return new Promise(function(ok){ setTimeout(ok, 30); }); }).then(next);
      })();
    }).catch(function(e){ console.warn('stickers', e); pasting = false; A.stickersDone(''); });
  }
  function dressed_(){ if(!can('me') || dressing) return; dressing = setTimeout(function more(){ dressing = 0; if(!map3 || !me || setup || GAME.on() || PHONE.planning) return void (me && !PHONE.planning && (dressing = setTimeout(more, 4000))); var l = lookOf(me.entry, dressed(me.entry)), k = JSON.stringify(l); if(k === wore) return; try { var o = cutouts(l); Object.keys(o).forEach(function(n){ A.me(n, o[n]); }); wore = k; } catch(e){ console.warn('cutouts', e); } }, 3000); }
  return { on: true, slides: can('slide'), dressed: dressed_, setup: can('ask'), skins: can('setup'), planning: /[?&]plan\b/.test(location.search), own: own, push: push, checked: function(){ checked = true; push(); }, picture: function(k, url){ A.picture(k, url); }, free: function(){ var w = innerWidth, h = innerHeight, t = gap.t, b = Math.max(t + 60, gap.b); return { x: 0, y: 1 - (t + b) / h, w: w, h: b - t }; } };
})();
