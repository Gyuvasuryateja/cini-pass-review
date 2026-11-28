const API_BASE = (window.location.port === '3000' || window.location.port === '' || window.location.port === '80')
  ? ''
  : 'http://localhost:8080';

const state = {
  token: localStorage.getItem('cinepass_token') || null,
  user: JSON.parse(localStorage.getItem('cinepass_user') || 'null'),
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

async function apiFetch(path, options = {}) {
  const headers = { 'Content-Type': 'application/json', ...(options.headers || {}) };
  if (state.token) {
    headers['Authorization'] = `Bearer ${state.token}`;
  }
  const res = await fetch(`${API_BASE}${path}`, { ...options, headers });
  const text = await res.text();
  const data = text ? JSON.parse(text) : null;
  if (!res.ok) {
    throw new Error(data?.message || data?.error || `Request failed (${res.status})`);
  }
  return data;
}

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
      <img class="movie-poster" src="${m.posterUrl || 'https://images.unsplash.com/photo-1489599849927-2ee91cede3ba?auto=format&fit=crop&w=600&q=80'}" alt="${m.title}" />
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
  if (!state.token || !state.user) {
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
    <p class="muted">Txn: ${b.transactionId}</p>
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
    showToast('Booking cancelled and refund initiated!');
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
      : `<strong style="color:#f87171">PASS ${res.status}</strong><p class="muted">Code: ${res.passCode}</p>`;
  } catch (err) {
    showToast(err.message);
  }
};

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
