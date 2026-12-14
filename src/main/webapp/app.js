const API = "api";
let currentUser = null;
let cachedBooks = [];

const el = (id) => document.getElementById(id);

// Show status/error banner
function showNotice(text, type = "success") {
  const box = el("notice");
  box.textContent = text;
  box.className = `notice ${type}`;
}

function clearNotice() {
  el("notice").className = "notice hidden";
  el("notice").textContent = "";
}

// Generic fetch helper that talks to our Jakarta Servlets
async function apiRequest(url, options = {}) {
  const response = await fetch(url, {
    ...options,
    headers: {
      "Content-Type": "application/json",
      ...(options.headers || {})
    }
  });
  const data = await response.json().catch(() => ({ message: "Unexpected server response." }));
  if (!response.ok) {
    throw new Error(data.message || "Request failed.");
  }
  return data;
}

// Switch between Student Login, Student Register, and Admin Login tabs
function switchAuthTab(tabName) {
  clearNotice();
  el("studentLoginForm").classList.toggle("hidden", tabName !== "studentLogin");
  el("studentRegisterForm").classList.toggle("hidden", tabName !== "studentRegister");
  el("adminLoginForm").classList.toggle("hidden", tabName !== "adminLogin");

  el("tabStudentLogin").classList.toggle("active", tabName === "studentLogin");
  el("tabStudentRegister").classList.toggle("active", tabName === "studentRegister");
  el("tabAdminLogin").classList.toggle("active", tabName === "adminLogin");
}

// Student Registration
async function studentRegister(event) {
  event.preventDefault();
  try {
    const res = await apiRequest(`${API}/auth/student/register`, {
      method: "POST",
      body: JSON.stringify({
        fullName: el("regName").value,
        email: el("regEmail").value,
        rollNumber: el("regRoll").value,
        department: el("regDept").value,
        password: el("regPassword").value
      })
    });
    el("studentRegisterForm").reset();
    switchAuthTab("studentLogin");
    showNotice(res.message, "success");
  } catch (err) {
    showNotice(err.message, "error");
  }
}

// Student Login
async function studentLogin(event) {
  event.preventDefault();
  try {
    currentUser = await apiRequest(`${API}/auth/student/login`, {
      method: "POST",
      body: JSON.stringify({
        email: el("stuLoginEmail").value,
        password: el("stuLoginPassword").value
      })
    });
    el("studentLoginForm").reset();
    openDashboard();
    showNotice("Welcome back, " + currentUser.fullName + "!", "success");
  } catch (err) {
    showNotice(err.message, "error");
  }
}

// Admin Login
async function adminLogin(event) {
  event.preventDefault();
  try {
    currentUser = await apiRequest(`${API}/auth/admin/login`, {
      method: "POST",
      body: JSON.stringify({
        username: el("adminIdentifier").value,
        password: el("adminPassword").value
      })
    });
    el("adminLoginForm").reset();
    openDashboard();
    showNotice("Logged in as Admin: " + currentUser.fullName, "success");
  } catch (err) {
    showNotice(err.message, "error");
  }
}

// Logout
async function logout() {
  try {
    await apiRequest(`${API}/auth/logout`, { method: "DELETE" });
  } catch (ignored) {}
  currentUser = null;
  el("dashboardSection").classList.add("hidden");
  el("authSection").classList.remove("hidden");
  el("logoutBtn").classList.add("hidden");
  el("userArea").textContent = "Not logged in";
  resetBookForm();
  showNotice("Logged out successfully.", "success");
}

// Render Student or Admin Dashboard based on session role
function openDashboard() {
  const isAdmin = currentUser.role === "ADMIN";
  el("authSection").classList.add("hidden");
  el("dashboardSection").classList.remove("hidden");
  el("logoutBtn").classList.remove("hidden");

  el("userArea").textContent = `${currentUser.fullName} (${currentUser.role})`;
  el("dashboardTitle").textContent = isAdmin ? "Admin Dashboard" : "Student Dashboard";
  el("welcomeText").textContent = isAdmin
    ? "Manage books, monitor availability, and view all student loans."
    : `Roll No: ${currentUser.rollNumber || "-"} | Department: ${currentUser.department || "-"}`;

  el("adminBookPanel").classList.toggle("hidden", !isAdmin);
  el("loansHeading").textContent = isAdmin ? "All Issued Books (All Students)" : "My Issued Books";
  el("statLoansLabel").textContent = isAdmin ? "Total Issued Now" : "My Issued Books";

  loadBooks();
  loadLoans();
}

// Load and display books (with optional search by title/author/category)
async function loadBooks() {
  try {
    const query = el("searchInput").value || "";
    const books = await apiRequest(`${API}/books?search=${encodeURIComponent(query)}`);
    cachedBooks = books;

    const totalAvailable = books.reduce((sum, b) => sum + b.availableCopies, 0);
    el("statTitles").textContent = books.length;
    el("statAvailable").textContent = totalAvailable;

    const isAdmin = currentUser && currentUser.role === "ADMIN";
    if (books.length === 0) {
      el("booksGrid").innerHTML = `<p class="muted">No matching books found.</p>`;
      return;
    }

    el("booksGrid").innerHTML = books.map((book) => {
      const available = book.availableCopies > 0;
      const badgeClass = available ? "ok" : "out";
      const badgeText = available
        ? `Available: ${book.availableCopies} of ${book.quantity}`
        : `Out of stock (0 of ${book.quantity})`;

      const actionButtons = isAdmin
        ? `
          <button class="btn secondary" onclick="startEditBook(${book.bookId})">Edit</button>
          <button class="btn danger" onclick="deleteBook(${book.bookId})">Delete</button>
        `
        : `
          <button class="btn primary" ${available ? "" : "disabled"} onclick="issueBook(${book.bookId})">
            ${available ? "Issue Book" : "Unavailable"}
          </button>
        `;

      return `
        <article class="book-card">
          <div>
            <h4>${escapeHtml(book.title)}</h4>
            <p class="book-meta"><strong>Author:</strong> ${escapeHtml(book.author)}</p>
            <p class="book-meta"><strong>Category:</strong> ${escapeHtml(book.category || "General")}</p>
            <p class="book-meta"><strong>Issued Copies:</strong> ${book.issuedCopies}</p>
            <span class="badge ${badgeClass}">${badgeText}</span>
          </div>
          <div class="card-actions">${actionButtons}</div>
        </article>
      `;
    }).join("");
  } catch (err) {
    showNotice(err.message, "error");
  }
}

function clearSearch() {
  el("searchInput").value = "";
  loadBooks();
}

// Admin: Add or Update a book
async function saveBook(event) {
  event.preventDefault();
  const editId = el("editBookId").value;
  const isEditing = editId !== "";

  const payload = {
    title: el("bookTitle").value,
    author: el("bookAuthor").value,
    category: el("bookCategory").value,
    quantity: Number(el("bookQuantity").value)
  };
  if (isEditing) {
    payload.bookId = Number(editId);
  }

  try {
    const res = await apiRequest(`${API}/books`, {
      method: isEditing ? "PUT" : "POST",
      body: JSON.stringify(payload)
    });
    resetBookForm();
    showNotice(res.message, "success");
    loadBooks();
  } catch (err) {
    showNotice(err.message, "error");
  }
}

function startEditBook(bookId) {
  const book = cachedBooks.find((b) => b.bookId === bookId);
  if (!book) return;

  el("editBookId").value = book.bookId;
  el("bookTitle").value = book.title;
  el("bookAuthor").value = book.author;
  el("bookCategory").value = book.category || "";
  el("bookQuantity").value = book.quantity;
  el("bookFormTitle").textContent = `Update Book #${book.bookId}`;
  el("saveBookBtn").textContent = "Update Book";
  el("cancelEditBtn").classList.remove("hidden");
  el("adminBookPanel").scrollIntoView({ behavior: "smooth" });
}

function resetBookForm() {
  el("bookForm").reset();
  el("editBookId").value = "";
  el("bookQuantity").value = 1;
  el("bookFormTitle").textContent = "Add New Book";
  el("saveBookBtn").textContent = "Add Book";
  el("cancelEditBtn").classList.add("hidden");
}

// Admin: Delete a book
async function deleteBook(bookId) {
  if (!confirm("Are you sure you want to delete this book?")) return;
  try {
    const res = await apiRequest(`${API}/books?id=${bookId}`, { method: "DELETE" });
    showNotice(res.message, "success");
    loadBooks();
    loadLoans();
  } catch (err) {
    showNotice(err.message, "error");
  }
}

// Student: Issue a book
async function issueBook(bookId) {
  try {
    const res = await apiRequest(`${API}/loans`, {
      method: "POST",
      body: JSON.stringify({ bookId })
    });
    showNotice(res.message, "success");
    loadBooks();
    loadLoans();
  } catch (err) {
    showNotice(err.message, "error");
  }
}

// Student or Admin: Load issued books
async function loadLoans() {
  try {
    const loans = await apiRequest(`${API}/loans`);
    const activeCount = loans.filter((l) => l.status === "ISSUED").length;
    el("statLoans").textContent = activeCount;

    const isAdmin = currentUser && currentUser.role === "ADMIN";
    el("loansHeaderRow").innerHTML = isAdmin
      ? "<th>Book</th><th>Author</th><th>Student</th><th>Roll No</th><th>Issue Date</th><th>Due Date</th><th>Return Date</th><th>Status</th><th>Action</th>"
      : "<th>Book</th><th>Author</th><th>Issue Date</th><th>Due Date</th><th>Return Date</th><th>Status</th><th>Action</th>";

    if (loans.length === 0) {
      el("loansBody").innerHTML = `<tr><td colspan="${isAdmin ? 9 : 7}" class="muted">No issued book records yet.</td></tr>`;
      return;
    }

    el("loansBody").innerHTML = loans.map((loan) => {
      const statusBadge = `<span class="badge ${loan.status === "ISSUED" ? "issued" : "returned"}">${loan.status}</span>`;
      const actionCell = loan.status === "ISSUED"
        ? `<button class="btn primary" onclick="returnBook(${loan.issueId})">Return Book</button>`
        : `<span class="muted">Completed</span>`;

      if (isAdmin) {
        return `
          <tr>
            <td><strong>${escapeHtml(loan.bookTitle)}</strong></td>
            <td>${escapeHtml(loan.bookAuthor)}</td>
            <td>${escapeHtml(loan.studentName)}</td>
            <td>${escapeHtml(loan.studentRollNumber || "-")}</td>
            <td>${escapeHtml(loan.issueDate)}</td>
            <td>${escapeHtml(loan.dueDate)}</td>
            <td>${escapeHtml(loan.returnDate || "-")}</td>
            <td>${statusBadge}</td>
            <td>${actionCell}</td>
          </tr>
        `;
      }

      return `
        <tr>
          <td><strong>${escapeHtml(loan.bookTitle)}</strong></td>
          <td>${escapeHtml(loan.bookAuthor)}</td>
          <td>${escapeHtml(loan.issueDate)}</td>
          <td>${escapeHtml(loan.dueDate)}</td>
          <td>${escapeHtml(loan.returnDate || "-")}</td>
          <td>${statusBadge}</td>
          <td>${actionCell}</td>
        </tr>
      `;
    }).join("");
  } catch (err) {
    showNotice(err.message, "error");
  }
}

// Student or Admin: Return an issued book
async function returnBook(issueId) {
  try {
    const res = await apiRequest(`${API}/loans`, {
      method: "PUT",
      body: JSON.stringify({ issueId })
    });
    showNotice(res.message, "success");
    loadBooks();
    loadLoans();
  } catch (err) {
    showNotice(err.message, "error");
  }
}

function escapeHtml(value) {
  return String(value ?? "").replace(/[&<>"']/g, (ch) => ({
    "&": "&amp;",
    "<": "&lt;",
    ">": "&gt;",
    '"': "&quot;",
    "'": "&#39;"
  }[ch]));
}

// Restore active session on page load/refresh
(async function restoreSession() {
  try {
    currentUser = await apiRequest(`${API}/auth/me`);
    openDashboard();
  } catch (ignored) {
    // User is not logged in yet
  }
})();

// --- Progressive Web App (PWA) Setup ---
let deferredInstallPrompt = null;

if ("serviceWorker" in navigator) {
  window.addEventListener("load", () => {
    navigator.serviceWorker
      .register("service-worker.js")
      .catch((err) => console.warn("Service worker registration failed:", err));
  });
}

window.addEventListener("beforeinstallprompt", (event) => {
  event.preventDefault();
  deferredInstallPrompt = event;
  const installBtn = el("installAppBtn");
  if (installBtn) {
    installBtn.classList.remove("hidden");
  }
});

async function installPWA() {
  if (!deferredInstallPrompt) return;
  deferredInstallPrompt.prompt();
  const choice = await deferredInstallPrompt.userChoice;
  deferredInstallPrompt = null;
  el("installAppBtn").classList.add("hidden");
  if (choice && choice.outcome === "accepted") {
    showNotice("Digital Library installed on your device!", "success");
  }
}

window.addEventListener("appinstalled", () => {
  deferredInstallPrompt = null;
  const installBtn = el("installAppBtn");
  if (installBtn) {
    installBtn.classList.add("hidden");
  }
});
