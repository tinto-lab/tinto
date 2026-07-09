/* Tinto Android — Play Store promo screenshot generator.
 * Recreates the 12 iOS App Store promo screens as faithful Android (Material 3)
 * composites. Screens are authored on a 390x844 logical canvas, then scaled into
 * a phone frame inside two poster layouts:
 *   - phone   : portrait 1080x1920 (9:16), tagline on top (mirrors iOS reference)
 *   - tablet  : landscape 1920x1080 (16:9), text left / phone right
 * Rendered to PNG with headless Chrome (tablet-10 uses device-scale-factor 1.333).
 */
const fs = require("fs");
const path = require("path");

const C = {
  bg: "#FAF9F7",
  ink: "#1A1815",
  subtle: "#787068",
  sand: "#EDE9E3",
  crail: "#C15F3C",
  poster: "#E8E3DC", // warm greige promo backdrop (matches iOS reference)
};

// muted brand confetti palette (matches the iOS reference look)
const CONFETTI = ["#C15F3C", "#E0B84B", "#3F9E8E", "#1A1815", "#9A8F86", "#E0B84B", "#C15F3C"];

/* ---------- small svg glyphs ---------- */
const coffee = (c, op = 1) =>
  `<svg class="ic" viewBox="0 0 24 24" fill="${c}" style="opacity:${op}"><path d="M20 3H4v10c0 2.21 1.79 4 4 4h6c2.21 0 4-1.79 4-4v-3h2c1.11 0 2-.89 2-2V5c0-1.11-.89-2-2-2zm0 5h-2V5h2v3zM4 19h16v2H4z"/></svg>`;
const starF = (c) =>
  `<svg class="ic" viewBox="0 0 24 24" fill="${c}"><path d="M12 17.27L18.18 21l-1.64-7.03L22 9.24l-7.19-.61L12 2 9.19 8.63 2 9.24l5.46 4.73L5.82 21z"/></svg>`;
const starO = (c) =>
  `<svg class="ic" viewBox="0 0 24 24" fill="none" stroke="${c}" stroke-width="1.6"><path d="M12 17.27L18.18 21l-1.64-7.03L22 9.24l-7.19-.61L12 2 9.19 8.63 2 9.24l5.46 4.73L5.82 21z"/></svg>`;
const arrowBack = (c) =>
  `<svg class="ic" viewBox="0 0 24 24" fill="${c}"><path d="M20 11H7.83l5.59-5.59L12 4l-8 8 8 8 1.41-1.41L7.83 13H20v-2z"/></svg>`;
const chevR = (c) =>
  `<svg class="ic" viewBox="0 0 24 24" fill="${c}"><path d="M8.59 16.59L13.17 12 8.59 7.41 10 6l6 6-6 6z"/></svg>`;
const plus = (c) =>
  `<svg class="ic" viewBox="0 0 24 24" fill="${c}"><path d="M19 13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z"/></svg>`;
const share = (c) =>
  `<svg class="ic" viewBox="0 0 24 24" fill="${c}"><path d="M18 16.08c-.76 0-1.44.3-1.96.77L8.91 12.7c.05-.23.09-.46.09-.7s-.04-.47-.09-.7l7.05-4.11c.54.5 1.25.81 2.04.81 1.66 0 3-1.34 3-3s-1.34-3-3-3-3 1.34-3 3c0 .24.04.47.09.7L8.04 9.81C7.5 9.31 6.79 9 6 9c-1.66 0-3 1.34-3 3s1.34 3 3 3c.79 0 1.5-.31 2.04-.81l7.12 4.16c-.05.21-.08.43-.08.65 0 1.61 1.31 2.92 2.92 2.92s2.92-1.31 2.92-2.92-1.31-2.92-2.92-2.92z"/></svg>`;
const edit = (c) =>
  `<svg class="ic" viewBox="0 0 24 24" fill="${c}"><path d="M3 17.25V21h3.75L17.81 9.94l-3.75-3.75L3 17.25zM20.71 7.04c.39-.39.39-1.02 0-1.41l-2.34-2.34a.9959.9959 0 00-1.41 0l-1.83 1.83 3.75 3.75 1.83-1.83z"/></svg>`;
const search = (c) =>
  `<svg class="ic" viewBox="0 0 24 24" fill="${c}"><path d="M15.5 14h-.79l-.28-.27a6.5 6.5 0 10-.7.7l.27.28v.79l5 4.99L20.49 19l-4.99-5zm-6 0A4.5 4.5 0 1114 9.5 4.5 4.5 0 019.5 14z"/></svg>`;
const place = (c) =>
  `<svg class="ic" viewBox="0 0 24 24" fill="none" stroke="${c}" stroke-width="1.7"><path d="M12 21s7-5.5 7-11a7 7 0 10-14 0c0 5.5 7 11 7 11z"/><circle cx="12" cy="10" r="2.4"/></svg>`;
const flag = (c) =>
  `<svg class="ic" viewBox="0 0 24 24" fill="none" stroke="${c}" stroke-width="1.7"><path d="M6 21V4M6 4h11l-2 4 2 4H6"/></svg>`;
const phone = (c) =>
  `<svg class="ic" viewBox="0 0 24 24" fill="${c}"><path d="M6.62 10.79a15.15 15.15 0 006.59 6.59l2.2-2.2a1 1 0 011.02-.24 11.36 11.36 0 003.56.57 1 1 0 011 1V20a1 1 0 01-1 1A17 17 0 013 4a1 1 0 011-1h3.5a1 1 0 011 1c0 1.24.2 2.45.57 3.57a1 1 0 01-.25 1l-2.2 2.22z"/></svg>`;
const mail = (c) =>
  `<svg class="ic" viewBox="0 0 24 24" fill="none" stroke="${c}" stroke-width="1.6"><rect x="3" y="5" width="18" height="14" rx="2.5"/><path d="M4 7l8 6 8-6"/></svg>`;
const camera = (c) =>
  `<svg class="ic" viewBox="0 0 24 24" fill="none" stroke="${c}" stroke-width="1.7"><rect x="3" y="6.5" width="18" height="13" rx="3"/><circle cx="12" cy="13" r="3.2"/><path d="M8 6.5l1.2-2h5.6L16 6.5"/></svg>`;
const rateReview = (c) =>
  `<svg class="ic" viewBox="0 0 24 24" fill="none" stroke="${c}" stroke-width="1.6"><path d="M4 5h16v11H8l-4 3.5z"/><path d="M12.5 8.2l.9 1.9 2 .2-1.5 1.4.4 2-1.8-1-1.8 1 .4-2L9.6 10.3l2-.2z" fill="${c}" stroke="none"/></svg>`;
const gift = (c) =>
  `<svg class="ic" viewBox="0 0 24 24" fill="none" stroke="${c}" stroke-width="1.6"><rect x="4" y="10" width="16" height="10" rx="1.5"/><path d="M3 7h18v3H3zM12 7v13"/><path d="M12 7S10.5 3.5 8.7 4C7 4.5 8 7 12 7zM12 7s1.5-3.5 3.3-3C17 4.5 16 7 12 7z"/></svg>`;
const navMap = (c) =>
  `<svg class="ic" viewBox="0 0 24 24" fill="none" stroke="${c}" stroke-width="1.6"><path d="M9 4L4 6v14l5-2 6 2 5-2V4l-5 2-6-2z"/><path d="M9 4v14M15 6v14"/></svg>`;
const navVerified = (c) =>
  `<svg class="ic" viewBox="0 0 24 24" fill="none" stroke="${c}" stroke-width="1.5"><path d="M12 2l2.2 1.6 2.7-.2 1 2.5 2.3 1.4-.6 2.6.9 2.6-2 1.7-.4 2.7-2.7.3L12 22l-2.4-1.5-2.7-.3-.4-2.7-2-1.7.9-2.6-.6-2.6 2.3-1.4 1-2.5 2.7.2z"/><path d="M8.5 12l2.3 2.3 4.5-4.6"/></svg>`;
const navPerson = (c) =>
  `<svg class="ic" viewBox="0 0 24 24" fill="none" stroke="${c}" stroke-width="1.6"><circle cx="12" cy="8" r="3.6"/><path d="M5 20c0-3.5 3.1-5.5 7-5.5s7 2 7 5.5"/></svg>`;
const navMore = (c) =>
  `<svg class="ic" viewBox="0 0 24 24" fill="${c}"><circle cx="5" cy="12" r="1.9"/><circle cx="12" cy="12" r="1.9"/><circle cx="19" cy="12" r="1.9"/></svg>`;
const navCoffee = (c) =>
  `<svg class="ic" viewBox="0 0 24 24" fill="none" stroke="${c}" stroke-width="1.5"><path d="M4 8h13v4a4 4 0 01-4 4H8a4 4 0 01-4-4V8z"/><path d="M17 9h2.2a2 2 0 010 4H17"/><path d="M4 20h13"/></svg>`;
const refresh = (c) =>
  `<svg class="ic" viewBox="0 0 24 24" fill="${c}"><path d="M17.65 6.35A7.95 7.95 0 0012 4a8 8 0 108 8h-2a6 6 0 11-1.76-4.24L13 11h7V4l-2.35 2.35z"/></svg>`;
const dblArrow = (c) =>
  `<svg class="ic" viewBox="0 0 24 24" fill="${c}"><path d="M5.6 6L4.2 7.4 8.8 12l-4.6 4.6L5.6 18l6-6zM12 6l-1.4 1.4L15.2 12l-4.6 4.6L12 18l6-6z"/></svg>`;
const sealCheck = (c, sw = 1.7) =>
  `<svg class="ic" viewBox="0 0 24 24" fill="none" stroke="${c}" stroke-width="${sw}"><path d="M12 2.5l1.9 1.5 2.4-.3 1 2.2 2.2 1-.3 2.4L21.4 13l-1.3 1.9.3 2.4-2.2 1-1 2.2-2.4-.3L12 21.5l-1.9-1.4-2.4.3-1-2.2-2.2-1 .3-2.4L2.6 13l1.3-1.9-.3-2.4 2.2-1 1-2.2 2.4.3z"/><path d="M8.5 12l2.4 2.4 4.6-4.8"/></svg>`;

/* ---------- Android status bar + chrome ---------- */
const statusBar = () => `
  <div class="statusbar">
    <div class="sb-time">9:41</div>
    <div class="sb-icons">
      <svg viewBox="0 0 24 16" class="sb-ic"><rect x="1" y="10" width="3" height="5" rx=".6"/><rect x="6" y="7" width="3" height="8" rx=".6"/><rect x="11" y="4" width="3" height="11" rx=".6"/><rect x="16" y="1" width="3" height="14" rx=".6"/></svg>
      <svg viewBox="0 0 24 18" class="sb-ic"><path d="M12 3C7.5 3 3.7 4.8 1 7.6l2 2C5.2 7.4 8.4 6 12 6s6.8 1.4 9 3.6l2-2C20.3 4.8 16.5 3 12 3zm0 6c-2.3 0-4.4.9-6 2.4l2 2c1-1 2.4-1.6 4-1.6s3 .6 4 1.6l2-2A8.5 8.5 0 0012 9zm0 6l2.5 2.5L12 20l-2.5-2.5L12 15z"/></svg>
      <svg viewBox="0 0 28 16" class="sb-ic"><rect x="1" y="2.5" width="23" height="11" rx="2.6" fill="none" stroke="currentColor" stroke-width="1.6"/><rect x="25" y="6" width="2.2" height="4" rx="1"/><rect x="3" y="4.5" width="19" height="7" rx="1.2"/></svg>
    </div>
  </div>`;

const bottomNav = (mode, active) => {
  const items =
    mode === "business"
      ? [
          ["My Cafes", navCoffee],
          ["Check-in", navVerified],
          ["Profile", navPerson],
          ["More", navMore],
        ]
      : [
          ["Explore", navMap],
          ["Check-in", navVerified],
          ["Profile", navPerson],
          ["More", navMore],
        ];
  return `<div class="bottomnav">${items
    .map(([label, ic], i) => {
      const on = i === active;
      const col = on ? C.ink : C.subtle;
      return `<div class="navitem">
        <div class="navpill ${on ? "on" : ""}">${ic(col)}</div>
        <div class="navlabel" style="color:${col}">${label}</div>
      </div>`;
    })
    .join("")}</div>`;
};

const largeTitle = (t, action = "") =>
  `<div class="largetitle"><span>${t}</span>${action ? `<span class="lt-action">${action}</span>` : ""}</div>`;

const inlineTitle = (t, { back = true, action = "" } = {}) =>
  `<div class="inlinetitle">
     <div class="it-side">${back ? `<span class="it-back">${arrowBack(C.ink)}</span>` : ""}</div>
     <div class="it-title">${t}</div>
     <div class="it-side it-right">${action}</div>
   </div>`;

/* deterministic pseudo-QR (25x25 with finder patterns) */
function qr(seed = 1, px = 8) {
  const N = 25;
  let s = seed * 9973;
  const rnd = () => {
    s = (s * 1103515245 + 12345) & 0x7fffffff;
    return s / 0x7fffffff;
  };
  const finder = (r, c) =>
    (r < 7 && c < 7) || (r < 7 && c >= N - 7) || (r >= N - 7 && c < 7);
  let cells = "";
  for (let r = 0; r < N; r++)
    for (let c = 0; c < N; c++) {
      let on;
      if (finder(r, c)) {
        // finder: outer ring + inner 3x3
        const lr = r < 7 ? r : r - (N - 7);
        const lc = c < 7 ? c : c - (N - 7);
        on = lr === 0 || lr === 6 || lc === 0 || lc === 6 || (lr >= 2 && lr <= 4 && lc >= 2 && lc <= 4);
      } else if ((r < 8 && c < 8) || (r < 8 && c >= N - 8) || (r >= N - 8 && c < 8)) {
        on = false; // quiet gap around finders
      } else {
        on = rnd() > 0.5;
      }
      if (on) cells += `<rect x="${c * px}" y="${r * px}" width="${px}" height="${px}"/>`;
    }
  return `<svg class="qr" viewBox="0 0 ${N * px} ${N * px}" fill="${C.ink}">${cells}</rect></svg>`.replace("</rect>", "");
}

/* ---------- 12 screens (return the middle content between statusbar & nav) ---------- */
const cafes = [
  ["The Daily Grind", "124 Market Street, San Francisco"],
  ["Blue Bottle Coffee", "66 Mint Plaza"],
  ["Ritual Coffee Roasters", "1026 Valencia Street"],
  ["Sightglass Coffee", "270 7th Street"],
  ["Four Barrel Coffee", "375 Valencia Street"],
  ["Saint Frank Coffee", "2340 Polk Street"],
];

const S = {};

S.explore = () => ({
  mode: "customer",
  active: 0,
  html: `
    ${largeTitle("Explore")}
    <div class="pad">
      <div class="searchbar">${search(C.subtle)}<span class="ph">Search cafes...</span></div>
      <div class="cardlist">
        ${cafes
          .map(
            ([n, a]) => `<div class="card"><div class="card-t">${n}</div><div class="card-s">${a}</div></div>`
          )
          .join("")}
      </div>
    </div>`,
});

S.cafeDetail = () => ({
  mode: "customer",
  active: 0,
  html: `
    ${inlineTitle("Cafe Details", { action: share(C.ink) })}
    <div class="detail-scroll">
      <div class="photohdr">${coffee("#B9AEA1", 0.9)}</div>
      <div class="pad">
        <div class="cafe-name">The Daily Grind</div>
        <div class="chiprow">
          <div class="chip">${rateReview(C.ink)}<span>Write a Review</span></div>
          <div class="chip">${gift(C.ink)}<span>My Loyalty Card</span><span class="dot"></span></div>
        </div>
        <div class="reviewsum">
          <div class="rs-left">${starO(C.ink)}<b>4.8</b></div>
          <div class="rs-div"></div>
          <div class="rs-right">23 reviews</div>
        </div>
        <div class="about">About</div>
        <div class="inforows">
          ${inforow(place(C.subtle), "Address", "124 Market Street, San Francisco")}
          <div class="idiv"></div>
          ${inforow(flag(C.subtle), "Country", "United States")}
          <div class="idiv"></div>
          ${inforow(phone(C.subtle), "Phone", "(415) 555-0142", true)}
          <div class="idiv"></div>
          ${inforow(camera(C.subtle), "Instagram", "@thedailygrind", true)}
        </div>
      </div>
    </div>`,
});

function inforow(icon, title, value, chevron = false) {
  return `<div class="inforow">
    <div class="ir-ic">${icon}</div>
    <div class="ir-txt"><div class="ir-title">${title}</div><div class="ir-value">${value}</div></div>
    ${chevron ? `<div class="ir-ch">${chevR(C.subtle)}</div>` : ""}
  </div>`;
}

function stampGrid(filled, goal = 5, redeemed = false, sparkleAt = -1) {
  let cells = "";
  for (let i = 0; i < goal; i++) {
    const on = i < filled;
    let g;
    if (redeemed) g = coffee(C.subtle, 0.32);
    else if (on) g = coffee(C.crail, 1);
    else g = coffee(C.subtle, 0.34);
    const sp = i === sparkleAt ? `<span class="sparkle">✨</span>` : "";
    cells += `<div class="stampcell">${g}${sp}</div>`;
  }
  return `<div class="stampgrid">${cells}</div>`;
}

S.loyaltyCard = () => ({
  mode: "customer",
  active: 0,
  html: `
    ${inlineTitle("Loyalty Card")}
    <div class="pad-loyal">
      <div class="loyalcard">
        ${stampGrid(5, 5)}
        <div class="lc-div"></div>
        <div class="lc-foot">
          <div class="lc-cafe">The Daily Grind</div>
          <div class="slide"><div class="slide-thumb">${dblArrow(C.bg)}</div><span class="slide-txt">Reward ready. Slide to redeem</span></div>
        </div>
      </div>
      <div class="loyalcard">
        ${stampGrid(3, 5)}
        <div class="lc-div"></div>
        <div class="lc-foot">
          <div class="lc-cafe">The Daily Grind</div>
          <div class="lc-label">Since Mar 2026 · 2 stamps to go</div>
        </div>
      </div>
      <div class="past">Past Rewards</div>
      <div class="loyalcard dim">
        ${stampGrid(0, 5, true)}
        <div class="lc-div"></div>
        <div class="lc-foot">
          <div class="lc-cafe">The Daily Grind</div>
          <div class="lc-label muted">Since Dec 2025 · Redeemed ✓</div>
        </div>
      </div>
    </div>`,
});

const reviews = [
  ["Sarah M.", "Jun 2", 5, "Best flat white in the city. The baristas remember my order and the loyalty card filled up fast — free coffee already!"],
  ["James T.", "May 28", 4, "Cozy spot with friendly staff. Gets busy at peak hours but the coffee is worth the wait."],
  ["Aisha K.", "May 21", 5, "My go-to for remote work. Great wifi, calm atmosphere, and excellent single-origin pour overs."],
  ["Diego R.", "May 15", 5, "The seasonal latte is fantastic. Love that I can track my stamps right in the app."],
];

S.reviews = () => ({
  mode: "customer",
  active: 0,
  html: `
    ${inlineTitle("The Daily Grind")}
    <div class="pad">
      <div class="rev-hdr">${starF(C.subtle)}<div><div class="rev-avg">4.8</div><div class="rev-cnt">23 reviews</div></div></div>
      <div class="rev-list">
        ${reviews
          .map(
            ([n, d, r, t]) => `<div class="rev-item">
              <div class="rev-top"><span class="rev-name">${n}</span><span class="rev-date">${d}</span></div>
              <div class="rev-stars">${Array.from({ length: 5 }, (_, i) => (i < r ? starF(C.subtle) : starO(C.subtle))).join("")}</div>
              <div class="rev-text">${t}</div>
            </div>`
          )
          .join("")}
      </div>
    </div>`,
});

S.ownerMyCafes = () => ({
  mode: "business",
  active: 0,
  html: `
    ${largeTitle("My Cafes", plus(C.ink))}
    <div class="pad">
      <div class="listcard">
        <div class="listrow"><span>The Daily Grind</span>${chevR(C.subtle)}</div>
        <div class="lr-div"></div>
        <div class="listrow"><span>Riverside Roastery</span>${chevR(C.subtle)}</div>
        <div class="lr-div"></div>
        <div class="listrow"><span>Corner Cup</span>${chevR(C.subtle)}</div>
      </div>
    </div>`,
});

S.ownerAddCafe = () => ({
  mode: "business",
  active: 0,
  html: `
    ${inlineTitle("New Venue", { action: `<span class="it-save">Save</span>` })}
    <div class="pad">
      <div class="formsec">VENUE</div>
      <div class="formcard">
        <div class="formrow">The Daily Grind</div><div class="fr-div"></div>
        <div class="formrow">@thedailygrind</div>
      </div>
      <div class="formsec">CONTACT</div>
      <div class="formcard">
        <div class="formrow">hello@dailygrind.com</div><div class="fr-div"></div>
        <div class="formrow">(415) 555-0142</div>
      </div>
      <div class="formsec">LOCATION</div>
      <div class="formcard">
        <div class="formrow">124 Market Street</div><div class="fr-div"></div>
        <div class="formrow">United States</div><div class="fr-div"></div>
        <div class="formrow uselocation">${navMap(C.ink)}<span>Use My Location</span></div>
      </div>
    </div>`,
});

S.ownerLoyalty = () => ({
  mode: "business",
  active: 0,
  html: `
    ${inlineTitle("The Daily Grind")}
    <div class="pad">
      <div class="sec-hdr"><span>Venue</span>${edit(C.subtle)}</div>
      <div class="venuecard">
        ${venueLine(place(C.subtle), "124 Market Street, United States")}
        ${venueLine(mail(C.subtle), "hello@dailygrind.com")}
        ${venueLine(phone(C.subtle), "(415) 555-0142")}
      </div>
      <div class="sec-hdr"><span>Loyalty Programs</span>${plus(C.subtle)}</div>
      ${program("5 check-ins", "Mar 14, 2026", true, [128, 12, 86])}
      ${program("8 check-ins", "Dec 2, 2025", false, [0, 0, 54])}
    </div>`,
});

function venueLine(icon, text) {
  return `<div class="venueline"><div class="vl-ic">${icon}</div><span>${text}</span></div>`;
}
function program(title, date, active, [a, r, d]) {
  return `<div class="progcard">
    <div class="prog-top">
      <div><div class="prog-title">${title}</div><div class="prog-date">${date}</div></div>
      <div class="prog-right">
        <div class="prog-badge ${active ? "" : "arch"}">${active ? "Active" : "Archived"}</div>
        <div class="prog-act ${active ? "archive" : ""}">${active ? "Archive" : "Restore"}</div>
      </div>
    </div>
    <div class="prog-div"></div>
    <div class="prog-stats">
      <div><div class="ps-n">${a}</div><div class="ps-l">Active</div></div>
      <div class="ps-sep"></div>
      <div><div class="ps-n">${r}</div><div class="ps-l">Redeemable</div></div>
      <div class="ps-sep"></div>
      <div><div class="ps-n">${d}</div><div class="ps-l">Redeemed</div></div>
    </div>
  </div>`;
}

S.ownerQr = () => ({
  mode: "business",
  active: 1,
  html: `
    ${largeTitle("Check-In Code")}
    <div class="qrscreen">
      <div class="qrcard">${qr(7)}</div>
      <div class="qr-cafe">The Daily Grind</div>
      <div class="qr-refresh">${refresh(C.ink)}<span>Refresh</span></div>
    </div>`,
});

S.scan = () => ({
  mode: "customer",
  active: 1,
  html: `
    ${largeTitle("Scan")}
    <div class="scanscreen">
      <div class="scanframe">
        <span class="corner tl"></span><span class="corner tr"></span>
        <span class="corner bl"></span><span class="corner br"></span>
        <div class="qrcard small">${qr(3)}<div class="qr-cafe sm">The Daily Grind</div></div>
      </div>
      <div class="scan-hint">Point your camera at a cafe's Tinto code</div>
    </div>`,
});

S.scanConfirm = () => ({
  mode: "customer",
  active: 1,
  html: `
    ${largeTitle("Scan")}
    <div class="scanscreen dimbg">
      <div class="scanframe faded">
        <span class="corner tl"></span><span class="corner tr"></span>
        <span class="corner bl"></span><span class="corner br"></span>
        <div class="qrcard small">${qr(3)}</div>
      </div>
    </div>`,
  overlay: `<div class="sheet">
      <div class="sheet-handle"></div>
      <div class="sheet-seal">${sealCheck(C.ink)}</div>
      <div class="sheet-sub">Check in at</div>
      <div class="sheet-cafe">The Daily Grind</div>
      <div class="sheet-btn">Check In!</div>
      <div class="sheet-cancel">Cancel</div>
    </div>`,
});

S.scanSuccess = () => ({
  mode: "customer",
  active: 1,
  confetti: true,
  html: `
    ${largeTitle("Scan")}
    <div class="scanscreen dimbg">
      <div class="scanframe faded">
        <span class="corner tl"></span><span class="corner tr"></span>
        <span class="corner bl"></span><span class="corner br"></span>
        <div class="qrcard small">${qr(3)}</div>
      </div>
    </div>`,
  overlay: `<div class="sheet short">
      <div class="sheet-handle"></div>
      <div class="successcircle">${checkThick(C.bg)}</div>
      <div class="sheet-cafe">Checked In!</div>
      <div class="sheet-sub big">The Daily Grind</div>
    </div>`,
});

const checkThick = (c) =>
  `<svg class="ic" viewBox="0 0 24 24" fill="none" stroke="${c}" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round"><path d="M5 12.5l4.2 4.5L19 7"/></svg>`;

S.checkinStamp = () => ({
  mode: "customer",
  active: 0,
  confetti: true,
  html: `
    ${inlineTitle("Loyalty Card")}
    <div class="pad-loyal">
      <div class="earned">Nice! You earned a stamp</div>
      <div class="loyalcard">
        ${stampGrid(4, 5, false, 3)}
        <div class="lc-div"></div>
        <div class="lc-foot">
          <div class="lc-cafe">The Daily Grind</div>
          <div class="lc-label">Since Mar 2026 · 1 stamp to go</div>
        </div>
      </div>
    </div>`,
});

/* Play listing keeps only the 8 key-feature screens (customer journey + the
 * business QR that closes the loop). The other definitions are retained below
 * so the full iOS-parity set can be re-enabled by adding their ids here. */
const KEEP = new Set([
  "01-explore",
  "02-cafe-detail",
  "03-loyalty-card",
  "04-reviews",
  "08-owner-qr-code",
  "09-checkin-scan",
  "11-checkin-success",
  "12-checkin-stamp",
]);

/* ordered set with taglines (mirrors the iOS 01..12) */
const SCREENS = [
  ["01-explore", S.explore, "Find your next\nfavorite cafe", "Search and discover local coffee shops", "Explore screen listing nearby coffee shops with a search bar."],
  ["02-cafe-detail", S.cafeDetail, "Know before\nyou go", "Reviews, details, and rewards in one place", "Cafe detail screen with rating, actions, and contact info."],
  ["03-loyalty-card", S.loyaltyCard, "Collect stamps,\nearn free coffee", "All your loyalty cards in one app", "Loyalty card screen with coffee stamps and a slide-to-redeem reward."],
  ["04-reviews", S.reviews, "Reviews from\nreal regulars", "See what the locals are saying", "Reviews screen showing average rating and customer reviews."],
  ["05-owner-my-cafes", S.ownerMyCafes, "Manage all\nyour cafes", "Your venues, all in one place", "My Cafes screen listing the venues a business owner manages."],
  ["06-owner-add-cafe", S.ownerAddCafe, "Add your cafe\nin minutes", "List a venue and start rewarding regulars", "New Venue form for adding a cafe with contact and location fields."],
  ["07-owner-loyalty", S.ownerLoyalty, "Loyalty programs\nthat work", "Set check-in goals and track every reward", "Owner screen with venue details and loyalty program statistics."],
  ["08-owner-qr-code", S.ownerQr, "Customers check in\nwith a scan", "Show your code — they collect a stamp", "Business check-in QR code screen for customers to scan."],
  ["09-checkin-scan", S.scan, "Scan to\ncheck in", "Point your camera at the cafe's code", "Scan screen with a QR scanning frame to check in at a cafe."],
  ["10-checkin-confirm", S.scanConfirm, "Confirm in\none tap", "Check in right at the counter", "Check-in confirmation sheet with a Check In button."],
  ["11-checkin-success", S.scanSuccess, "You're\nchecked in!", "Instant confirmation every visit", "Check-in success screen with a confirmation checkmark and confetti."],
  ["12-checkin-stamp", S.checkinStamp, "Earn a stamp\nevery visit", "Watch your rewards grow", "Loyalty card earning a new stamp with a celebratory confetti burst."],
];

/* ---------- CSS (shared for the 390x844 screen + posters) ---------- */
const css = `
* { box-sizing: border-box; margin:0; padding:0; }
:root{ --ink:${C.ink}; --sub:${C.subtle}; --sand:${C.sand}; --bg:${C.bg}; --crail:${C.crail}; }
body { font-family: Roboto, "Helvetica Neue", Arial, sans-serif; -webkit-font-smoothing:antialiased; }
.ic{ display:block; width:100%; height:100%; }

/* poster wrappers */
.poster{ background:${C.poster}; overflow:hidden; position:relative; }
.poster.portrait{ width:1080px; height:1920px; display:flex; flex-direction:column; align-items:center; padding-top:70px; }
.poster.landscape{ width:1920px; height:1080px; display:flex; flex-direction:row; align-items:center; }

.headline{ text-align:center; color:${C.ink}; padding:0 60px; }
.headline h1{ font-size:78px; font-weight:800; line-height:1.02; letter-spacing:-1.5px; white-space:pre-line; }
.headline p{ font-size:37px; font-weight:400; color:${C.subtle}; margin-top:26px; letter-spacing:-.3px; }

.landscape .textblock{ flex:0 0 46%; padding:0 40px 0 110px; }
.landscape .textblock h1{ text-align:left; font-size:96px; font-weight:800; line-height:1.02; letter-spacing:-2px; white-space:pre-line; color:${C.ink}; }
.landscape .textblock p{ text-align:left; font-size:42px; color:${C.subtle}; margin-top:34px; }
.landscape .stage{ flex:1; height:100%; display:flex; align-items:center; justify-content:center; }

/* phone frame */
.frame{ position:relative; background:#0b0a09; border-radius:60px; padding:13px;
  box-shadow: 0 40px 90px rgba(60,45,35,.28), 0 8px 24px rgba(60,45,35,.18); }
.frame .screenwrap{ border-radius:47px; overflow:hidden; background:${C.bg}; }
.portrait .frame{ margin-top:56px; }

/* the 390x844 device screen */
.screen{ width:390px; height:844px; background:${C.bg}; position:relative; overflow:hidden;
  display:flex; flex-direction:column; color:${C.ink}; }

.statusbar{ height:44px; flex:0 0 44px; display:flex; align-items:center; justify-content:space-between; padding:0 22px 0 26px; }
.sb-time{ font-weight:700; font-size:15px; color:${C.ink}; letter-spacing:.3px; }
.sb-icons{ display:flex; align-items:center; gap:6px; color:${C.ink}; }
.sb-ic{ height:14px; fill:${C.ink}; }
.sb-icons svg:nth-child(1){ width:17px; } .sb-icons svg:nth-child(2){ width:18px; } .sb-icons svg:nth-child(3){ width:26px; }

.body{ flex:1; overflow:hidden; display:flex; flex-direction:column; }
.pad{ padding:0 16px; }
.pad-loyal{ padding:16px; display:flex; flex-direction:column; gap:16px; }

.bottomnav{ height:64px; flex:0 0 64px; display:flex; background:${C.bg}; border-top:1px solid rgba(0,0,0,.04); }
.navitem{ flex:1; display:flex; flex-direction:column; align-items:center; justify-content:center; gap:3px; }
.navpill{ width:22px; height:22px; display:flex; align-items:center; justify-content:center; position:relative; }
.navpill.on::before{ content:""; position:absolute; width:56px; height:30px; border-radius:16px; background:${C.sand}; z-index:0; }
.navpill .ic{ position:relative; z-index:1; width:22px; height:22px; }
.navlabel{ font-size:11px; }

/* titles */
.largetitle{ display:flex; align-items:center; padding:12px 16px; }
.largetitle span{ font-size:34px; font-weight:800; letter-spacing:-.5px; color:${C.ink}; }
.largetitle .lt-action{ margin-left:auto; width:26px; height:26px; }
.largetitle .lt-action .ic{ width:26px; height:26px; }
.inlinetitle{ height:52px; display:flex; align-items:center; padding:0 6px; }
.it-side{ width:56px; display:flex; align-items:center; }
.it-right{ justify-content:flex-end; }
.it-back{ width:26px; height:26px; margin-left:8px; }
.it-title{ flex:1; text-align:center; font-size:17px; font-weight:700; color:${C.ink}; }
.it-save{ font-size:16px; font-weight:700; color:${C.ink}; padding-right:10px; }

/* explore */
.searchbar{ display:flex; align-items:center; gap:8px; background:${C.sand}; border-radius:10px; padding:11px 12px; }
.searchbar .ic{ width:20px; height:20px; }
.searchbar .ph{ color:${C.subtle}; font-size:16px; }
.cardlist{ display:flex; flex-direction:column; gap:8px; margin-top:14px; }
.card{ background:${C.bg}; border-radius:12px; padding:15px 16px; box-shadow:0 1px 4px rgba(60,45,35,.10); }
.card-t{ font-size:17px; font-weight:600; color:${C.ink}; }
.card-s{ font-size:15px; color:${C.subtle}; margin-top:6px; }

/* cafe detail */
.detail-scroll{ flex:1; display:flex; flex-direction:column; gap:18px; }
.photohdr{ height:190px; background:${C.sand}; display:flex; align-items:center; justify-content:center; }
.photohdr .ic{ width:120px; height:120px; }
.cafe-name{ font-size:31px; font-weight:800; letter-spacing:-.5px; }
.chiprow{ display:flex; gap:10px; margin-top:16px; }
.chip{ position:relative; display:flex; align-items:center; gap:6px; border:1px solid rgba(120,112,104,.4); border-radius:20px; padding:7px 13px; font-size:14px; color:${C.ink}; }
.chip .ic{ width:16px; height:16px; }
.chip .dot{ position:absolute; top:-3px; right:-3px; width:8px; height:8px; border-radius:50%; background:${C.crail}; }
.reviewsum{ display:flex; align-items:center; background:rgba(237,233,227,.6); border-radius:10px; padding:12px 0; margin-top:16px; }
.rs-left{ flex:1; display:flex; align-items:center; justify-content:center; gap:6px; font-size:15px; }
.rs-left .ic{ width:18px; height:18px; } .rs-left b{ font-weight:700; }
.rs-div{ width:1px; height:30px; background:rgba(120,112,104,.3); }
.rs-right{ flex:1; text-align:center; color:${C.subtle}; font-size:15px; }
.about{ font-size:22px; font-weight:800; margin-top:20px; }
.inforows{ margin-top:12px; }
.inforow{ display:flex; align-items:center; padding:8px 0; }
.ir-ic{ width:24px; height:24px; margin-right:16px; }
.ir-title{ font-size:12px; color:${C.subtle}; }
.ir-value{ font-size:16px; color:${C.ink}; margin-top:1px; }
.ir-ch{ width:18px; height:18px; margin-left:auto; }
.idiv{ height:1px; background:${C.sand}; margin-left:40px; }

/* loyalty */
.loyalcard{ background:${C.bg}; border-radius:18px; box-shadow:0 3px 14px rgba(60,45,35,.14); }
.loyalcard.dim{ box-shadow:0 1px 6px rgba(60,45,35,.08); opacity:.92; }
.stampgrid{ display:grid; grid-template-columns:repeat(5,1fr); gap:14px; padding:24px 22px; }
.stampcell{ position:relative; display:flex; align-items:center; justify-content:center; }
.stampcell .ic{ width:34px; height:34px; }
.sparkle{ position:absolute; top:-6px; right:2px; font-size:15px; }
.lc-div{ height:1px; background:${C.sand}; margin:0 20px; }
.lc-foot{ padding:14px 20px; }
.lc-cafe{ font-size:11px; color:${C.subtle}; }
.lc-label{ font-size:15px; font-weight:700; color:${C.ink}; margin-top:4px; }
.lc-label.muted{ color:${C.subtle}; font-weight:700; }
.slide{ position:relative; height:44px; background:${C.sand}; border-radius:22px; margin-top:8px; display:flex; align-items:center; justify-content:center; }
.slide-thumb{ position:absolute; left:4px; top:4px; width:52px; height:36px; border-radius:18px; background:${C.crail}; display:flex; align-items:center; justify-content:center; }
.slide-thumb .ic{ width:20px; height:20px; }
.slide-txt{ font-size:12px; color:${C.subtle}; padding-left:30px; }
.past{ font-size:17px; font-weight:600; padding:0 4px; }

/* reviews */
.rev-hdr{ display:flex; align-items:center; gap:14px; padding:14px 4px 6px; }
.rev-hdr .ic{ width:52px; height:52px; }
.rev-avg{ font-size:44px; font-weight:800; line-height:1; }
.rev-cnt{ font-size:16px; color:${C.subtle}; margin-top:4px; }
.rev-list{ margin-top:6px; }
.rev-item{ padding:16px 0; border-top:1px solid ${C.sand}; }
.rev-item:first-child{ border-top:none; }
.rev-top{ display:flex; justify-content:space-between; align-items:center; }
.rev-name{ font-size:17px; font-weight:700; }
.rev-date{ font-size:14px; color:${C.subtle}; }
.rev-stars{ display:flex; gap:2px; margin:7px 0 8px; }
.rev-stars .ic{ width:15px; height:15px; }
.rev-text{ font-size:15px; color:${C.subtle}; line-height:1.35; }

/* owner my cafes + form */
.listcard{ background:${C.bg}; border-radius:12px; box-shadow:0 1px 4px rgba(60,45,35,.10); padding:0 16px; }
.listrow{ display:flex; align-items:center; justify-content:space-between; padding:16px 0; font-size:17px; }
.listrow .ic{ width:20px; height:20px; }
.lr-div{ height:1px; background:${C.sand}; }
.formsec{ font-size:13px; letter-spacing:.6px; color:${C.subtle}; margin:20px 0 8px 6px; }
.formcard{ background:${C.bg}; border-radius:12px; box-shadow:0 1px 4px rgba(60,45,35,.10); padding:0 16px; }
.formrow{ padding:17px 0; font-size:16px; color:${C.ink}; }
.fr-div{ height:1px; background:${C.sand}; }
.uselocation{ display:flex; align-items:center; gap:10px; }
.uselocation .ic{ width:20px; height:20px; }

/* owner loyalty */
.sec-hdr{ display:flex; align-items:center; justify-content:space-between; color:${C.subtle}; font-size:20px; font-weight:600; margin:18px 0 10px; }
.sec-hdr .ic{ width:22px; height:22px; }
.venuecard{ background:${C.bg}; border-radius:14px; box-shadow:0 1px 5px rgba(60,45,35,.10); padding:16px; display:flex; flex-direction:column; gap:14px; }
.venueline{ display:flex; align-items:center; gap:12px; font-size:16px; }
.vl-ic{ width:22px; height:22px; }
.progcard{ background:${C.bg}; border-radius:14px; box-shadow:0 2px 8px rgba(60,45,35,.12); padding:16px; margin-bottom:14px; }
.prog-top{ display:flex; justify-content:space-between; align-items:flex-start; }
.prog-title{ font-size:20px; font-weight:700; }
.prog-date{ font-size:14px; color:${C.subtle}; margin-top:4px; }
.prog-right{ text-align:right; }
.prog-badge{ display:inline-block; border:1px solid ${C.ink}; border-radius:14px; padding:3px 12px; font-size:13px; }
.prog-badge.arch{ border-color:${C.subtle}; color:${C.subtle}; }
.prog-act{ font-size:14px; color:${C.subtle}; margin-top:8px; }
.prog-act.archive{ color:${C.crail}; }
.prog-div{ height:1px; background:${C.sand}; margin:14px 0; }
.prog-stats{ display:flex; align-items:center; text-align:center; }
.prog-stats > div:not(.ps-sep){ flex:1; }
.ps-n{ font-size:20px; font-weight:700; }
.ps-l{ font-size:13px; color:${C.subtle}; margin-top:2px; }
.ps-sep{ width:1px; height:34px; background:${C.sand}; }

/* qr / scan */
.qrscreen{ flex:1; display:flex; flex-direction:column; align-items:center; justify-content:center; gap:22px; padding-bottom:40px; }
.qrcard{ background:#fff; border-radius:24px; padding:22px; box-shadow:0 10px 30px rgba(60,45,35,.18); }
.qrcard .qr{ width:210px; height:210px; display:block; }
.qrcard.small{ padding:16px; border-radius:20px; }
.qrcard.small .qr{ width:150px; height:150px; }
.qr-cafe{ font-size:20px; font-weight:700; }
.qr-cafe.sm{ font-size:14px; font-weight:700; text-align:center; margin-top:8px; }
.qr-refresh{ display:flex; align-items:center; gap:8px; background:${C.sand}; border-radius:22px; padding:10px 22px; font-size:16px; }
.qr-refresh .ic{ width:18px; height:18px; }
.scanscreen{ flex:1; position:relative; display:flex; align-items:center; justify-content:center; }
.scanscreen.dimbg{ background:#d9d5d0; }
.scan-hint{ position:absolute; bottom:22px; left:0; right:0; text-align:center; color:${C.subtle}; font-size:15px; }
.scanframe{ position:relative; width:210px; height:210px; display:flex; align-items:center; justify-content:center; }
.scanframe.faded .qrcard{ opacity:.85; }
.corner{ position:absolute; width:40px; height:40px; border:5px solid ${C.crail}; }
.corner.tl{ top:0; left:0; border-right:none; border-bottom:none; border-radius:8px 0 0 0; }
.corner.tr{ top:0; right:0; border-left:none; border-bottom:none; border-radius:0 8px 0 0; }
.corner.bl{ bottom:0; left:0; border-right:none; border-top:none; border-radius:0 0 0 8px; }
.corner.br{ bottom:0; right:0; border-left:none; border-top:none; border-radius:0 0 8px 0; }

/* bottom sheet (confirm / success) rendered in a full-screen overlay above the nav */
.overlay{ position:absolute; inset:0; z-index:6; }
.sheet{ position:absolute; left:0; right:0; bottom:0; background:${C.bg}; border-radius:26px 26px 0 0;
  padding:14px 24px 30px; display:flex; flex-direction:column; align-items:center;
  box-shadow:0 -10px 40px rgba(0,0,0,.15); }
.sheet-handle{ width:40px; height:5px; border-radius:3px; background:rgba(120,112,104,.45); margin-bottom:26px; }
.sheet-seal{ width:70px; height:70px; margin:10px 0 18px; }
.sheet-sub{ font-size:15px; color:${C.subtle}; }
.sheet-sub.big{ font-size:17px; margin-top:8px; }
.sheet-cafe{ font-size:26px; font-weight:800; margin-top:4px; }
.sheet-btn{ width:100%; background:${C.ink}; color:${C.bg}; text-align:center; font-size:17px; font-weight:700;
  border-radius:16px; padding:17px 0; margin-top:26px; }
.sheet-cancel{ font-size:16px; color:${C.subtle}; margin-top:18px; }
.sheet.short{ min-height:340px; justify-content:center; padding-bottom:60px; }
.successcircle{ width:80px; height:80px; border-radius:50%; background:${C.ink}; display:flex; align-items:center; justify-content:center; margin:14px 0 20px; }
.successcircle .ic{ width:42px; height:42px; }

/* checkin stamp */
.earned{ text-align:center; color:${C.crail}; font-size:16px; font-weight:600; }
`;

/* ---------- assemble ---------- */
function deviceScreen(s) {
  return `<div class="screen">
    ${statusBar()}
    <div class="body">${s.html}</div>
    ${bottomNav(s.mode, s.active)}
    ${s.overlay ? `<div class="overlay">${s.overlay}</div>` : ""}
    ${s.confetti ? confettiHTML() : ""}
  </div>`;
}

function confettiHTML() {
  let s = 12345;
  const rnd = () => ((s = (s * 1103515245 + 12345) & 0x7fffffff), s / 0x7fffffff);
  let out = "";
  for (let i = 0; i < 70; i++) {
    const x = rnd() * 100;
    const y = rnd() * 62; // upper area
    const w = 8 + rnd() * 7;
    const h = 5 + rnd() * 5;
    const rot = rnd() * 360;
    const col = CONFETTI[Math.floor(rnd() * CONFETTI.length)];
    out += `<span style="left:${x}%;top:${y}%;width:${w}px;height:${h}px;background:${col};transform:rotate(${rot}deg)"></span>`;
  }
  return `<div class="confetti">${out}</div>`;
}

const frame = (s) =>
  `<div class="frame"><div class="screenwrap">${deviceScreen(s)}</div></div>`;

function portraitPoster(def) {
  const [, builder, tagline, subtitle] = def;
  const s = builder();
  return `<div class="poster portrait">
    <div class="headline"><h1>${tagline}</h1><p>${subtitle}</p></div>
    ${frame(s)}
  </div>`;
}

function landscapePoster(def) {
  const [, builder, tagline, subtitle] = def;
  const s = builder();
  return `<div class="poster landscape">
    <div class="textblock"><h1>${tagline}</h1><p>${subtitle}</p></div>
    <div class="stage">${frame(s)}</div>
  </div>`;
}

const confettiCss = `
.confetti{ position:absolute; inset:0; pointer-events:none; z-index:10; }
.confetti span{ position:absolute; border-radius:1.5px; }
`;

function page(inner, { scalePhone }) {
  // scalePhone: how much to scale the 390px screen inside the frame
  const scaleCss = `.screenwrap .screen{ transform:scale(${scalePhone}); transform-origin:top left; }
    .screenwrap{ width:${Math.round(390 * scalePhone)}px; height:${Math.round(844 * scalePhone)}px; }`;
  return `<!doctype html><html><head><meta charset="utf-8"><style>${css}${confettiCss}${scaleCss}</style></head>
    <body>${inner}</body></html>`;
}

const outDir = path.join(__dirname, "html");
fs.mkdirSync(outDir, { recursive: true });
const manifest = [];

for (const def of SCREENS) {
  const name = def[0];
  if (!KEEP.has(name)) continue;
  // phone portrait: frame screen width target ~ 660 -> scale 660/390
  fs.writeFileSync(
    path.join(outDir, `phone_${name}.html`),
    page(portraitPoster(def), { scalePhone: 660 / 390 })
  );
  manifest.push({ file: `phone_${name}.html`, out: `phone/${name}.png`, w: 1080, h: 1920, dsf: 1 });

  // tablet landscape: frame screen height target ~ 900 -> scale 900/844
  const tabHtml = page(landscapePoster(def), { scalePhone: 900 / 844 });
  fs.writeFileSync(path.join(outDir, `tablet_${name}.html`), tabHtml);
  manifest.push({ file: `tablet_${name}.html`, out: `tablet-7/${name}.png`, w: 1920, h: 1080, dsf: 1 });
  manifest.push({ file: `tablet_${name}.html`, out: `tablet-10/${name}.png`, w: 1920, h: 1080, dsf: 1.3333333 });
}

fs.writeFileSync(path.join(__dirname, "manifest.json"), JSON.stringify(manifest, null, 2));
// alt-text list
fs.writeFileSync(
  path.join(__dirname, "alt-text.txt"),
  SCREENS.filter((d) => KEEP.has(d[0])).map((d) => `${d[0]}: ${d[4]}`).join("\n")
);
console.log("wrote", manifest.length, "targets,", SCREENS.length * 2, "html files");
