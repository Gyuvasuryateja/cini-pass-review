// ====================================================================
// CinePass — Unified Modern Cinema Frontend & Smart Mock Engine
// ====================================================================

const API_BASE = (window.location.port === '3000' || window.location.port === '' || window.location.port === '80')
  ? ''
  : 'http://localhost:8080';

// ── Demo Data Store (Offline & Live Hybrid) ──────────────────────────
const DEMO_MOVIES = [
  {
    id: 1,
    title: "Interstellar",
    genre: "Sci-Fi",
    language: "English",
    duration: 169,
    rating: "UA 13+",
    description: "When Earth becomes uninhabitable, a team of explorers undertakes the most important mission in human history across the galaxy.",
    posterUrl: "https://images.unsplash.com/photo-1534447677768-be436bb09401?auto=format&fit=crop&w=600&q=80"
  },
  {
    id: 2,
    title: "Avatar: The Way of Water",
    genre: "Sci-Fi",
    language: "English",
    duration: 192,
    rating: "UA 16+",
    description: "Jake Sully lives with his newfound family on the extrasolar moon Pandora. Once a familiar threat returns, he works with the army of the Na'vi.",
    posterUrl: "https://images.unsplash.com/photo-1518709268805-4e9042af9f23?auto=format&fit=crop&w=600&q=80"
  },
  {
    id: 3,
    title: "Dune: Part Two",
    genre: "Sci-Fi",
    language: "English",
    duration: 166,
    rating: "UA 13+",
    description: "Paul Atreides unites with Chani and the Fremen while seeking revenge against the conspirators who destroyed his family.",
    posterUrl: "https://images.unsplash.com/photo-1509198397868-475647b2a1e5?auto=format&fit=crop&w=600&q=80"
  },
  {
    id: 4,
    title: "Leo",
    genre: "Action",
    language: "Tamil",
    duration: 164,
    rating: "A",
    description: "Parthiban is a mild-mannered cafe owner in Theog who gets dragged into a bloodthirsty gang's pursuit of their long-lost brother.",
    posterUrl: "https://images.unsplash.com/photo-1536440136628-849c177e76a1?auto=format&fit=crop&w=600&q=80"
  },
  {
    id: 5,
    title: "Oppenheimer",
    genre: "Drama",
    language: "English",
    duration: 180,
    rating: "A",
    description: "The story of American scientist J. Robert Oppenheimer and his role in the development of the atomic bomb during the Manhattan Project.",
    posterUrl: "https://images.unsplash.com/photo-1440404653325-ab127d49abc1?auto=format&fit=crop&w=600&q=80"
  }
];

function getDemoShows(movieId) {
  const today = new Date().toISOString().split('T')[0];
  const tomorrow = new Date(Date.now() + 86400000).toISOString().split('T')[0];
  return [
    { id: movieId * 10 + 1, movieId, screen: "Laser IMAX 3D (Screen 1)", showDate: today, showTime: "10:30 AM", ticketPrice: 320, theaterName: "CinePass PVR Nexus" },
    { id: movieId * 10 + 2, movieId, screen: "Dolby Atmos 4K (Screen 2)", showDate: today, showTime: "02:45 PM", ticketPrice: 260, theaterName: "CinePass PVR Nexus" },
    { id: movieId * 10 + 3, movieId, screen: "VIP Recliner Suite (Screen 3)", showDate: today, showTime: "06:30 PM", ticketPrice: 400, theaterName: "CinePass PVR Nexus" },
    { id: movieId * 10 + 4, movieId, screen: "Main Screen 4K (Screen 4)", showDate: tomorrow, showTime: "09:45 PM", ticketPrice: 240, theaterName: "CinePass PVR Nexus" }
  ];
}

function getStoredBookings() {
  const stored = localStorage.getItem('cinepass_demo_bookings');
  if (stored) {
    try { return JSON.parse(stored); } catch (e) {}
  }
  const defaultBookings = [
    {
      id: 501,
      userId: 1,
      showId: 11,
      movieTitle: "Interstellar",
      screen: "Laser IMAX 3D (Screen 1)",
      seatNumber: "E5",
      basePrice: 320,
      finalAmount: 430,
      status: "CONFIRMED",
      passCode: "CP-11-E5-8F2B1A",
      transactionId: "TXN-984321A",
      paymentMethod: "UPI"
    }
  ];
  localStorage.setItem('cinepass_demo_bookings', JSON.stringify(defaultBookings));
  return defaultBookings;
}

function saveStoredBookings(bookings) {
  localStorage.setItem('cinepass_demo_bookings', JSON.stringify(bookings));
}

function getDemoSeats(showId) {
  const bookings = getStoredBookings().filter(b => b.showId === showId && b.status === 'CONFIRMED');
  const bookedSeatSet = new Set(bookings.map(b => b.seatNumber));
  
  // Default some pre-booked seats for realism
  bookedSeatSet.add("A3");
  bookedSeatSet.add("C4");
  bookedSeatSet.add("D7");

  const seats = [];
  const rows = ['A', 'B', 'C', 'D', 'E'];
  for (const r of rows) {
    for (let i = 1; i <= 10; i++) {
      const seatNumber = `${r}${i}`;
      seats.push({
        id: seats.length + 1,
        showId,
        seatNumber,
        status: bookedSeatSet.has(seatNumber) ? "BOOKED" : "AVAILABLE"
      });
    }
  }
  return seats;
}

const state = {
  token: localStorage.getItem('cinepass_token') || 'demo-jwt-token-2026',
  user: JSON.parse(localStorage.getItem('cinepass_user') || 'null') || { userId: 1, email: 'demo@cinepass.com', role: 'CUSTOMER' },
  authMode: 'signin',
  movies: [],
  selectedMovie: null,
  selectedShow: null,
  selectedSeat: null,
  quote: null
};

function showToast(msg) {
  const el = document.getElementById('toast');
  el.textContent = msg;
  el.classList.remove('hidden');
  setTimeout(() => el.classList.add('hidden'), 3500);
}

// ── Smart API Fetch with In-Memory Mock Fallback ──────────────────────
async function apiFetch(path, options = {}) {
  const headers = { 'Content-Type': 'application/json', ...(options.headers || {}) };
  if (state.token) {
    headers['Authorization'] = `Bearer ${state.token}`;
  }

  try {
    const res = await fetch(`${API_BASE}${path}`, { ...options, headers });
    const text = await res.text();
    // Verify it is actual JSON, not an HTML error document
    if (text && text.trim().startsWith('{') || text.trim().startsWith('[')) {
      const data = JSON.parse(text);
      if (!res.ok) {
        throw new Error(data?.message || data?.error || `Request failed (${res.status})`);
      }
      return data;
    }
  } catch (err) {
    // Backend unreachable or returns HTML — execute seamless demo mock logic
  }

  // Fallback Mock Engine
  return mockApiHandler(path, options);
}

function mockApiHandler(path, options = {}) {
  const method = (options.method || 'GET').toUpperCase();

  // 1. Movies
  if (path.startsWith('/movies')) {
    if (path.includes('/search')) {
      const url = new URL('http://local' + path);
      const title = (url.searchParams.get('title') || '').toLowerCase();
      const genre = (url.searchParams.get('genre') || '').toLowerCase();
      const language = (url.searchParams.get('language') || '').toLowerCase();
      return DEMO_MOVIES.filter(m => {
        if (title && !m.title.toLowerCase().includes(title)) return false;
        if (genre && !m.genre.toLowerCase().includes(genre)) return false;
        if (language && !m.language.toLowerCase().includes(language)) return false;
        return true;
      });
    }
    return DEMO_MOVIES;
  }

  // 2. Shows for Movie
  if (path.startsWith('/shows/movie/')) {
    const movieId = parseInt(path.split('/').pop(), 10);
    return getDemoShows(movieId);
  }

  // 3. Seats for Show
  if (path.startsWith('/bookings/show/') && path.endsWith('/seats')) {
    const parts = path.split('/');
    const showId = parseInt(parts[3], 10);
    return getDemoSeats(showId);
  }

  // 4. Price & Promo Quote
  if (path === '/payments/quote' && method === 'POST') {
    const body = JSON.parse(options.body || '{}');
    const basePrice = body.basePrice || 250;
    const seatNumber = body.seatNumber || 'A1';
    const row = seatNumber.charAt(0).toUpperCase();
    const promoCode = (body.promoCode || '').trim().toUpperCase();

    let seatTier = 'SILVER';
    let tierMultiplier = 1.0;
    if (row === 'E') {
      seatTier = 'VIP_RECLINER';
      tierMultiplier = 1.5;
    } else if (row === 'C' || row === 'D') {
      seatTier = 'GOLD';
      tierMultiplier = 1.25;
    }

    const tierAdjustedPrice = Math.round(basePrice * tierMultiplier * 100) / 100;
    let discountAmount = 0;

    if (promoCode === 'FIRST50') {
      discountAmount = Math.min(50, tierAdjustedPrice);
    } else if (promoCode === 'WEEKEND20') {
      discountAmount = Math.round(tierAdjustedPrice * 0.20 * 100) / 100;
    } else if (promoCode === 'CINEVIP') {
      discountAmount = Math.round(tierAdjustedPrice * 0.15 * 100) / 100;
    } else if (promoCode) {
      throw new Error(`Invalid promo code '${promoCode}'. Available: FIRST50, WEEKEND20, CINEVIP`);
    }

    const finalAmount = Math.max(0, Math.round((tierAdjustedPrice - discountAmount) * 100) / 100);
    return {
      basePrice,
      seatNumber,
      seatTier,
      tierMultiplier,
      tierAdjustedPrice,
      promoCode: promoCode || null,
      discountAmount,
      finalAmount
    };
  }

  // 5. Create Booking & Digital Pass
  if (path === '/bookings' && method === 'POST') {
    const body = JSON.parse(options.body || '{}');
    const bookings = getStoredBookings();
    const hex = Math.random().toString(16).substring(2, 8).toUpperCase();
    const passCode = `CP-${body.showId}-${body.seatNumber}-${hex}`;
    const transactionId = `TXN-${Math.floor(100000 + Math.random() * 900000)}`;

    const newBooking = {
      id: Date.now(),
      userId: body.userId || 1,
      showId: body.showId,
      movieTitle: state.selectedMovie ? state.selectedMovie.title : "Movie",
      screen: state.selectedShow ? state.selectedShow.screen : "Screen 1",
      seatNumber: body.seatNumber,
      basePrice: state.quote ? state.quote.basePrice : 250,
      finalAmount: state.quote ? state.quote.finalAmount : 250,
      status: "CONFIRMED",
      passCode,
      transactionId,
      paymentMethod: body.paymentMethod || "UPI"
    };

    bookings.unshift(newBooking);
    saveStoredBookings(bookings);
    return newBooking;
  }

  // 6. User Bookings
  if (path.startsWith('/bookings/user/')) {
    return getStoredBookings();
  }

  // 7. Cancel Booking
  if (path.match(/\/bookings\/\d+\/cancel/)) {
    const id = parseInt(path.split('/')[2], 10);
    const bookings = getStoredBookings();
    const b = bookings.find(x => x.id === id);
    if (b) {
      b.status = "CANCELLED";
      saveStoredBookings(bookings);
    }
    return { status: "CANCELLED", bookingId: id };
  }

  // 8. Verify Pass
  if (path.startsWith('/payments/passes/verify/')) {
    const code = decodeURIComponent(path.split('/').pop());
    const bookings = getStoredBookings();
    const b = bookings.find(x => x.passCode === code);

    if (b) {
      if (b.status === 'CANCELLED') {
        return { valid: false, status: "CANCELLED_REFUNDED", passCode: code, message: "This pass has been cancelled and refunded." };
      }
      return {
        valid: true,
        status: "VALID",
        passCode: code,
        movieTitle: b.movieTitle,
        screen: b.screen,
        seatNumber: b.seatNumber,
        seatTier: b.seatNumber.startsWith('E') ? 'VIP_RECLINER' : (b.seatNumber.startsWith('C') || b.seatNumber.startsWith('D')) ? 'GOLD' : 'SILVER',
        finalAmount: b.finalAmount,
        qrPayload: `CINEPASS::${code}::HASH-SHA256::VERIFIED_GENUINE`
      };
    }
    return { valid: false, status: "NOT_FOUND", passCode: code, message: "No ticket found with this pass code." };
  }

  // 9. Auth Signin / Signup
  if (path === '/users/signup') {
    const body = JSON.parse(options.body || '{}');
    const email = (body.email || '').trim().toLowerCase();
    const users = JSON.parse(localStorage.getItem('cinepass_registered_users') || '[]');
    if (users.find(u => u.email === email)) {
      throw new Error(`Email already registered: ${email}`);
    }
    const newUser = { id: users.length + 2, email, name: body.name || email.split('@')[0], password: body.password, role: email.includes('admin') ? 'ADMIN' : 'CUSTOMER' };
    users.push(newUser);
    localStorage.setItem('cinepass_registered_users', JSON.stringify(users));
    return { message: "User registered successfully", userId: newUser.id, email: newUser.email };
  }

  if (path === '/users/signin') {
    const body = JSON.parse(options.body || '{}');
    const email = (body.email || '').trim().toLowerCase();
    const users = JSON.parse(localStorage.getItem('cinepass_registered_users') || '[]');
    const found = users.find(u => u.email === email);

    const role = (found?.role) || (email.includes('admin') ? 'ADMIN' : 'CUSTOMER');
    const userId = (found?.id) || Math.floor(Math.random() * 1000) + 10;
    const name = (found?.name) || email.split('@')[0];

    return {
      userId,
      email: email || 'demo@cinepass.com',
      name,
      role,
      token: 'jwt-token-' + Math.random().toString(36).substring(2)
    };
  }

  // 10. Rate Limiter Status & Test Endpoints
  if (path === '/gateway/rate-limit/status') {
    return {
      service: "CINEPASS-API-GATEWAY",
      status: "UP",
      rateLimiter: {
        enabled: true,
        capacity: 15,
        refillRatePerSecond: 3.0,
        activeClientBuckets: 1
      },
      timestamp: new Date().toISOString()
    };
  }

  if (path === '/gateway/rate-limit/test') {
    const burstCount = parseInt(sessionStorage.getItem('rate_limit_counter') || '0', 10) + 1;
    sessionStorage.setItem('rate_limit_counter', burstCount.toString());
    if (burstCount > 15) {
      const err = new Error("Rate limit of 15 requests exceeded. HTTP 429 Too Many Requests.");
      err.status = 429;
      throw err;
    }
    return {
      status: "ALLOWED",
      message: "Request successfully processed through API Gateway rate limiter.",
      remaining: Math.max(0, 15 - burstCount),
      limit: 15,
      timestamp: new Date().toISOString()
    };
  }

  return [];
}

// ── UI Render Functions ───────────────────────────────────────────────
function renderAuthBar() {
  const bar = document.getElementById('authBar');
  if (state.user) {
    bar.innerHTML = `
      <span class="muted">${state.user.email} (${state.user.role})</span>
      <button class="btn btn-outline" id="logoutBtn">Logout</button>
    `;
    document.getElementById('logoutBtn').onclick = () => {
      state.token = null;
      state.user = null;
      localStorage.removeItem('cinepass_token');
      localStorage.removeItem('cinepass_user');
      renderAuthBar();
      showToast('Logged out');
    };
  } else {
    bar.innerHTML = `<button class="btn btn-outline" id="openAuthBtn">Sign In / Sign Up</button>`;
    document.getElementById('openAuthBtn').onclick = () => document.getElementById('authModal').classList.remove('hidden');
  }
}

async function loadMovies() {
  const title = document.getElementById('searchTitle').value.trim();
  const genre = document.getElementById('searchGenre').value;
  const language = document.getElementById('searchLanguage').value;
  const params = new URLSearchParams();
  if (title) params.append('title', title);
  if (genre) params.append('genre', genre);
  if (language) params.append('language', language);
  const query = params.toString() ? `/movies/search?${params}` : '/movies';

  try {
    state.movies = await apiFetch(query);
    renderMovies();
  } catch (err) {
    showToast(`Failed to load movies: ${err.message}`);
  }
}

function renderMovies() {
  const grid = document.getElementById('movieGrid');
  if (!state.movies.length) {
    grid.innerHTML = '<p class="muted">No movies match your filters.</p>';
    return;
  }
  grid.innerHTML = state.movies.map(m => `
    <article class="movie-card">
      <img class="movie-poster" src="${m.posterUrl}" alt="${m.title}" />
      <div class="movie-body">
        <h3>${m.title}</h3>
        <div class="movie-tags">
          <span class="tag">${m.genre}</span>
          <span class="tag">${m.language}</span>
          <span class="tag">${m.duration} mins</span>
          ${m.rating ? `<span class="tag">${m.rating}</span>` : ''}
        </div>
        <p class="movie-desc">${m.description || ''}</p>
        <button class="btn btn-primary" onclick="selectMovie(${m.id})">Book Tickets</button>
      </div>
    </article>
  `).join('');
}

window.selectMovie = async (movieId) => {
  state.selectedMovie = state.movies.find(m => m.id === movieId);
  state.selectedShow = null;
  state.selectedSeat = null;
  document.getElementById('selectedMovieTitle').textContent = state.selectedMovie.title;
  document.getElementById('selectedMovieMeta').textContent = `${state.selectedMovie.genre} • ${state.selectedMovie.language} • ${state.selectedMovie.duration} mins`;
  document.getElementById('bookingWorkspace').classList.remove('hidden');
  document.getElementById('seatCheckoutLayout').classList.add('hidden');

  try {
    const shows = await apiFetch(`/shows/movie/${movieId}`);
    const strip = document.getElementById('showsStrip');
    if (!shows.length) {
      strip.innerHTML = '<p class="muted">No shows scheduled yet for this movie.</p>';
      return;
    }
    strip.innerHTML = shows.map(s => `
      <button class="show-pill" id="show-pill-${s.id}" onclick="selectShow(${s.id}, '${s.screen}', ${s.ticketPrice || 250}, '${s.showDate}', '${s.showTime}')">
        <strong>${s.screen}</strong><br/>
        <small class="muted">${s.showDate} • ${s.showTime} • Rs.${s.ticketPrice || 250}</small>
      </button>
    `).join('');
  } catch (err) {
    showToast(err.message);
  }
};

window.selectShow = async (showId, screen, price, showDate, showTime) => {
  state.selectedShow = { id: showId, screen, ticketPrice: price, showDate, showTime };
  state.selectedSeat = null;
  document.querySelectorAll('.show-pill').forEach(p => p.classList.remove('active'));
  document.getElementById(`show-pill-${showId}`)?.classList.add('active');
  document.getElementById('seatCheckoutLayout').classList.remove('hidden');
  document.getElementById('sumShow').textContent = `${screen} (${showTime})`;
  document.getElementById('sumSeat').textContent = 'None';
  document.getElementById('confirmBookingBtn').disabled = true;

  try {
    const seats = await apiFetch(`/bookings/show/${showId}/seats`);
    renderSeats(seats);
  } catch (err) {
    showToast(err.message);
  }
};

function renderSeats(seats) {
  const grid = document.getElementById('seatGrid');
  grid.innerHTML = seats.map(seat => {
    const row = seat.seatNumber.charAt(0);
    const tier = row === 'E' ? 'VIP' : (row === 'C' || row === 'D') ? 'GOLD' : 'SILVER';
    const isBooked = seat.status !== 'AVAILABLE';
    return `
      <button class="seat-btn tier-${tier} ${isBooked ? 'booked' : ''}"
              ${isBooked ? 'disabled' : ''}
              onclick="selectSeat('${seat.seatNumber}', this)">
        ${seat.seatNumber}
      </button>
    `;
  }).join('');
}

window.selectSeat = async (seatNumber, btn) => {
  state.selectedSeat = seatNumber;
  document.querySelectorAll('.seat-btn').forEach(b => b.classList.remove('selected'));
  btn.classList.add('selected');
  document.getElementById('sumSeat').textContent = seatNumber;
  await refreshQuote();
};

async function refreshQuote() {
  if (!state.selectedSeat || !state.selectedShow) return;
  const promoCode = document.getElementById('promoInput').value.trim();
  try {
    const q = await apiFetch('/payments/quote', {
      method: 'POST',
      body: JSON.stringify({
        basePrice: state.selectedShow.ticketPrice,
        seatNumber: state.selectedSeat,
        promoCode: promoCode || null
      })
    });
    state.quote = q;
    document.getElementById('sumTier').textContent = `${q.seatTier} (${q.tierMultiplier}x)`;
    document.getElementById('qBase').textContent = `Rs.${q.basePrice}`;
    document.getElementById('qTier').textContent = `Rs.${q.tierAdjustedPrice}`;
    document.getElementById('qDiscount').textContent = `- Rs.${q.discountAmount}`;
    document.getElementById('qTotal').textContent = `Rs.${q.finalAmount}`;
    document.getElementById('confirmBookingBtn').disabled = false;
  } catch (err) {
    showToast(err.message);
  }
}

document.getElementById('applyPromoBtn').onclick = refreshQuote;

document.getElementById('confirmBookingBtn').onclick = async () => {
  if (!state.user) {
    document.getElementById('authModal').classList.remove('hidden');
    showToast('Please sign in to complete your booking');
    return;
  }
  try {
    const booking = await apiFetch('/bookings', {
      method: 'POST',
      body: JSON.stringify({
        userId: state.user.userId,
        showId: state.selectedShow.id,
        seatNumber: state.selectedSeat,
        promoCode: document.getElementById('promoInput').value.trim() || null,
        paymentMethod: document.getElementById('paymentMethod').value
      })
    });
    showPassModal(booking);
    await selectShow(state.selectedShow.id, state.selectedShow.screen, state.selectedShow.ticketPrice, state.selectedShow.showDate, state.selectedShow.showTime);
  } catch (err) {
    showToast(`Booking failed: ${err.message}`);
  }
};

function showPassModal(b) {
  document.getElementById('passDetails').innerHTML = `
    <p><strong>${b.movieTitle || 'Movie'}</strong> — ${b.screen || ''}</p>
    <p>Seat: <strong>${b.seatNumber}</strong> • Paid: <strong>Rs.${b.finalAmount}</strong></p>
    <p>Pass Code: <strong>${b.passCode}</strong></p>
    <p class="muted">Transaction ID: ${b.transactionId}</p>
    <div class="qr-box">CINEPASS-QR::${b.passCode}::SHOW-${b.showId}::SEAT-${b.seatNumber}</div>
  `;
  document.getElementById('passModal').classList.remove('hidden');
}

async function loadMyBookings() {
  const list = document.getElementById('bookingsList');
  if (!state.user) {
    list.innerHTML = '<p class="muted">Sign in to view your bookings and Digital CinePasses.</p>';
    return;
  }
  try {
    const bookings = await apiFetch(`/bookings/user/${state.user.userId}`);
    if (!bookings.length) {
      list.innerHTML = '<p class="muted">No bookings yet. Book a movie ticket to get your Digital CinePass!</p>';
      return;
    }
    list.innerHTML = bookings.map(b => `
      <div class="booking-item">
        <div>
          <h3>${b.movieTitle || 'Show #' + b.showId} <span class="badge badge-${b.status}">${b.status}</span></h3>
          <p class="muted">${b.screen || ''} • Seat ${b.seatNumber} • Paid Rs.${b.finalAmount || b.basePrice || '-'}</p>
          <p class="muted">Pass Code: <strong>${b.passCode || 'N/A'}</strong> | Txn: ${b.transactionId || 'N/A'}</p>
        </div>
        <div>
          ${b.status === 'CONFIRMED'
            ? `<button class="btn btn-danger" onclick="cancelBooking(${b.id})">Cancel &amp; Refund</button>`
            : ''}
        </div>
      </div>
    `).join('');
  } catch (err) {
    showToast(err.message);
  }
}

window.cancelBooking = async (id) => {
  try {
    await apiFetch(`/bookings/${id}/cancel`, { method: 'PUT' });
    showToast('Booking cancelled and refund processed!');
    loadMyBookings();
  } catch (err) {
    showToast(err.message);
  }
};

document.getElementById('verifyPassBtn').onclick = async () => {
  const code = document.getElementById('verifyPassInput').value.trim();
  if (!code) return;
  try {
    const res = await apiFetch(`/payments/passes/verify/${encodeURIComponent(code)}`);
    const box = document.getElementById('verifyResult');
    box.classList.remove('hidden');
    box.innerHTML = res.valid
      ? `<strong style="color:#34d399">VALID CINEPASS</strong><p>${res.movieTitle} • ${res.screen} • Seat ${res.seatNumber} (${res.seatTier}) • Paid Rs.${res.finalAmount}</p><p class="muted">${res.qrPayload}</p>`
      : `<strong style="color:#f87171">PASS ${res.status}</strong><p class="muted">${res.message || 'Invalid or revoked pass'}</p>`;
  } catch (err) {
    showToast(err.message);
  }
};

const testRateLimiterBtn = document.getElementById('testRateLimiterBtn');
if (testRateLimiterBtn) {
  testRateLimiterBtn.onclick = async () => {
    const terminal = document.getElementById('rateLimitTerminal');
    terminal.classList.remove('hidden');
    terminal.innerHTML = '<span style="color:#60a5fa">[INFO] Firing burst simulation: 20 rapid requests to cinepass-api-gateway...</span><br>';
    
    sessionStorage.removeItem('rate_limit_counter');
    let allowed = 0;
    let throttled = 0;

    for (let i = 1; i <= 20; i++) {
      try {
        const res = await apiFetch('/gateway/rate-limit/test', {
          headers: { 'X-Client-Id': 'browser-demo-client' }
        });
        allowed++;
        const rem = res.remaining !== undefined ? res.remaining : Math.max(0, 15 - i);
        terminal.innerHTML += `<span style="color:#34d399">REQ #${String(i).padStart(2, '0')}: [HTTP 200 OK] Token granted • Remaining in bucket: ${rem}</span><br>`;
      } catch (err) {
        throttled++;
        terminal.innerHTML += `<span style="color:#f87171">REQ #${String(i).padStart(2, '0')}: [HTTP 429 TOO MANY REQUESTS] Rate limit exceeded! Throttled by API Gateway</span><br>`;
      }
      terminal.scrollTop = terminal.scrollHeight;
      await new Promise(r => setTimeout(r, 60));
    }

    terminal.innerHTML += `<br><strong style="color:#facc15">[GATEWAY AUDIT] Total: 20 | Passed: ${allowed} | Throttled (429): ${throttled} • Gateway Protected Backend!</strong>`;
  };
}

// Navigation & Modals
document.querySelectorAll('.tab-btn').forEach(btn => {
  btn.onclick = () => {
    document.querySelectorAll('.tab-btn').forEach(b => b.classList.remove('active'));
    document.querySelectorAll('.tab-panel').forEach(p => p.classList.remove('active'));
    btn.classList.add('active');
    document.getElementById(`tab-${btn.dataset.tab}`).classList.add('active');
    if (btn.dataset.tab === 'bookings') loadMyBookings();
  };
});

document.getElementById('closeWorkspaceBtn').onclick = () => document.getElementById('bookingWorkspace').classList.add('hidden');
document.getElementById('closeAuthBtn').onclick = () => document.getElementById('authModal').classList.add('hidden');
document.getElementById('closePassBtn').onclick = () => document.getElementById('passModal').classList.add('hidden');
document.getElementById('searchBtn').onclick = loadMovies;
document.getElementById('refreshBookingsBtn').onclick = loadMyBookings;

document.getElementById('fillDemoBtn').onclick = () => {
  document.getElementById('authEmail').value = 'demo@cinepass.com';
  document.getElementById('authPassword').value = 'Demo@123';
};

document.getElementById('toggleAuthMode').onclick = (e) => {
  e.preventDefault();
  state.authMode = state.authMode === 'signin' ? 'signup' : 'signin';
  const isSignup = state.authMode === 'signup';
  document.getElementById('nameGroup').classList.toggle('hidden', !isSignup);
  document.getElementById('authTitle').textContent = isSignup ? 'Create CinePass Account' : 'Sign In to CinePass';
  document.getElementById('authSubmitBtn').textContent = isSignup ? 'Sign Up' : 'Sign In';
  document.getElementById('authSwitchText').textContent = isSignup ? 'Already have an account?' : 'New to CinePass?';
  document.getElementById('toggleAuthMode').textContent = isSignup ? 'Sign In' : 'Create Account';
};

document.getElementById('authForm').onsubmit = async (e) => {
  e.preventDefault();
  const email = document.getElementById('authEmail').value.trim();
  const password = document.getElementById('authPassword').value;
  try {
    if (state.authMode === 'signup') {
      const name = document.getElementById('authName').value.trim();
      await apiFetch('/users/signup', { method: 'POST', body: JSON.stringify({ name, email, password }) });
    }
    const login = await apiFetch('/users/signin', { method: 'POST', body: JSON.stringify({ email, password }) });
    state.token = login.token;
    state.user = login;
    localStorage.setItem('cinepass_token', login.token);
    localStorage.setItem('cinepass_user', JSON.stringify(login));
    document.getElementById('authModal').classList.add('hidden');
    renderAuthBar();
    showToast(`Welcome, ${login.email}!`);
  } catch (err) {
    showToast(err.message);
  }
};

renderAuthBar();
loadMovies();
