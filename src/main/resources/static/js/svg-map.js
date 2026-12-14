function renderStoreSvgMap(svgId, stores, userCoords, routeStops = []) {
    const svg = document.getElementById(svgId);
    if (!svg) return;

    const W = 620, H = 440, PAD = 48;
    const dw = W - PAD * 2, dh = H - PAD * 2;

    const toSvg = (x, y) => ({
        sx: PAD + (Math.max(0, Math.min(100, x)) / 100) * dw,
        sy: (H - PAD) - (Math.max(0, Math.min(100, y)) / 100) * dh
    });

    let html = `
      <defs>
        <marker id="lgf-arrow" markerWidth="8" markerHeight="8" refX="6" refY="3" orient="auto">
          <path d="M0,0 L0,6 L8,3 z" fill="#f97316"/>
        </marker>
      </defs>
      <rect width="${W}" height="${H}" fill="#f4f8f0"/>
      <rect x="${PAD}" y="${PAD}" width="${dw}" height="${dh}" fill="#edf5e6" rx="8"/>`;

    // Grid lines (0..100 step 20)
    for (let v = 0; v <= 100; v += 20) {
        const p = toSvg(v, v);
        html += `<line x1="${p.sx}" y1="${PAD}" x2="${p.sx}" y2="${H - PAD}" stroke="#d8e8ce" stroke-width="1"/>`;
        html += `<line x1="${PAD}" y1="${p.sy}" x2="${W - PAD}" y2="${p.sy}" stroke="#d8e8ce" stroke-width="1"/>`;
        html += `<text x="${p.sx}" y="${H - PAD + 16}" text-anchor="middle" fill="#7c9a6d" font-size="10">${v}</text>`;
        html += `<text x="${PAD - 8}" y="${p.sy + 4}" text-anchor="end" fill="#7c9a6d" font-size="10">${v}</text>`;
    }

    // Route path arrows
    const stopIds = new Set(routeStops.map(s => s.storeId || s.id));
    if (userCoords && routeStops.length > 0) {
        const pts = [{ x: userCoords.x, y: userCoords.y }, ...routeStops.map(s => ({ x: s.xCoordinate, y: s.yCoordinate }))];
        for (let i = 0; i < pts.length - 1; i++) {
            const p1 = toSvg(pts[i].x, pts[i].y);
            const p2 = toSvg(pts[i + 1].x, pts[i + 1].y);
            html += `<line x1="${p1.sx}" y1="${p1.sy}" x2="${p2.sx}" y2="${p2.sy}" stroke="#f97316" stroke-width="2.5" stroke-dasharray="6,3" marker-end="url(#lgf-arrow)"/>`;
        }
    }

    // Store pins
    stores.forEach(s => {
        const p = toSvg(s.xCoordinate, s.yCoordinate);
        const isRoute = stopIds.has(s.id);
        const color = isRoute ? '#f97316' : '#16a34a';
        const r = isRoute ? 9 : 7;
        const label = escapeHtml(s.locality || s.name);
        html += `
          <g class="map-store-pin" style="cursor:pointer" onclick="window.location.href='/store-detail.html?id=${s.id}'">
            <circle cx="${p.sx}" cy="${p.sy}" r="${r}" fill="${color}" stroke="#ffffff" stroke-width="2.5"/>
            <text x="${p.sx}" y="${p.sy - 11}" text-anchor="middle" fill="#1e293b" font-size="10" font-weight="600">${label}</text>
          </g>`;
    });

    // User pin
    if (userCoords) {
        const u = toSvg(userCoords.x, userCoords.y);
        html += `
          <g>
            <circle cx="${u.sx}" cy="${u.sy}" r="10" fill="#3b82f6" opacity="0.22"/>
            <circle cx="${u.sx}" cy="${u.sy}" r="6.5" fill="#2563eb" stroke="#ffffff" stroke-width="2.5"/>
            <text x="${u.sx}" y="${u.sy + 18}" text-anchor="middle" fill="#1d4ed8" font-size="10" font-weight="700">You</text>
          </g>`;
    }

    svg.innerHTML = html;
}
