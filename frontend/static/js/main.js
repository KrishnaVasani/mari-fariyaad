/* ===================================================================
   Mari-Fariyaad - GVP Campus Complaint Portal
   Core Interactive Application Logic (Vanilla JavaScript)
   Talks to the Spring Boot + JWT + MySQL backend.
   =================================================================== */

const JWT_STORAGE_KEY = "gvp_jwt_token";
const MAX_PHOTO_BYTES = 10 * 1024 * 1024; // 10 MB
const MAX_VIDEO_BYTES = 50 * 1024 * 1024; // 50 MB

document.addEventListener("DOMContentLoaded", () => {
  document.documentElement.setAttribute("data-bs-theme", "light");
  initLanguage();
  bindGlobalEvents();
  refreshAuthNav();
});

function getSavedLanguage() {
  try {
    const val = localStorage.getItem("gvp_lang");
    if (val && ["gu", "en", "hi"].includes(val)) return val;
    const match = document.cookie.match(/(?:^|;\s*)gvp_lang=([a-z]{2})/);
    if (match && ["gu", "en", "hi"].includes(match[1])) return match[1];
  } catch (e) {
    // fallback
  }
  return "gu";
}

let currentLang = getSavedLanguage();
let translations = {};

if (typeof window !== "undefined" && window.GVP_TRANSLATIONS && window.GVP_TRANSLATIONS[currentLang]) {
  translations = window.GVP_TRANSLATIONS[currentLang];
}

/* ===================== JWT & Fetch Helpers ===================== */

function getStoredToken() {
  try {
    return localStorage.getItem(JWT_STORAGE_KEY) || sessionStorage.getItem(JWT_STORAGE_KEY) || "";
  } catch (e) {
    return "";
  }
}

function storeToken(token, rememberMe) {
  if (!token) return;
  try {
    clearStoredToken();
    if (rememberMe) {
      localStorage.setItem(JWT_STORAGE_KEY, token);
    } else {
      sessionStorage.setItem(JWT_STORAGE_KEY, token);
    }
  } catch (e) {
    // ignore storage restrictions; HttpOnly cookie remains active
  }
}

function clearStoredToken() {
  try {
    localStorage.removeItem(JWT_STORAGE_KEY);
    sessionStorage.removeItem(JWT_STORAGE_KEY);
  } catch (e) {
    // ignore
  }
}

async function apiRequest(url, options = {}) {
  const token = getStoredToken();
  const headers = {
    "X-Requested-With": "XMLHttpRequest",
    ...(token ? { Authorization: `Bearer ${token}` } : {}),
    ...(options.headers || {}),
  };

  const res = await fetch(url, {
    credentials: "same-origin",
    ...options,
    headers,
  });

  let data = null;
  try {
    data = await res.json();
  } catch (e) {
    data = null;
  }

  if (!res.ok) {
    const message = (data && data.message) || `${t("msg_request_failed")} (${res.status})`;
    const err = new Error(message);
    err.status = res.status;
    err.data = data;
    throw err;
  }
  return data;
}

async function apiJson(url, method, body) {
  return apiRequest(url, {
    method,
    headers: { "Content-Type": "application/json" },
    body: body !== undefined ? JSON.stringify(body) : undefined,
  });
}

async function getCurrentUser() {
  try {
    return await apiRequest("/api/auth/me");
  } catch (e) {
    return null;
  }
}

function showAlert(container, message, type = "danger") {
  if (!container) {
    alert(message);
    return;
  }
  container.innerHTML = `<div class="alert alert-${type} py-2 mb-3">${escapeHtml(message)}</div>`;
}

function escapeHtml(str) {
  const div = document.createElement("div");
  div.textContent = str == null ? "" : String(str);
  return div.innerHTML;
}

function formatDateTime(iso) {
  if (!iso) return "";
  try {
    return new Date(iso).toLocaleString(currentLang === "gu" ? "gu-IN" : currentLang === "hi" ? "hi-IN" : "en-IN");
  } catch (e) {
    return String(iso);
  }
}

/* ===================== Language Translation Manager ===================== */

async function initLanguage() {
  if (typeof window !== "undefined" && window.GVP_TRANSLATIONS && window.GVP_TRANSLATIONS[currentLang]) {
    translations = window.GVP_TRANSLATIONS[currentLang];
    applyTranslations();
    return;
  }

  const candidateUrls = [
    `/lang/${currentLang}.json`,
    `/static/lang/${currentLang}.json`,
    `../static/lang/${currentLang}.json`,
    `static/lang/${currentLang}.json`,
  ];

  for (const url of candidateUrls) {
    try {
      const res = await fetch(url);
      if (res.ok) {
        translations = await res.json();
        applyTranslations();
        return;
      }
    } catch (err) {
      // try next
    }
  }

  if (typeof window !== "undefined" && window.GVP_TRANSLATIONS) {
    translations = window.GVP_TRANSLATIONS[currentLang] || window.GVP_TRANSLATIONS.gu || {};
  }
  applyTranslations();
}

function switchLanguage(langKey) {
  if (!langKey || !["gu", "en", "hi"].includes(langKey)) return;
  currentLang = langKey;
  try {
    localStorage.setItem("gvp_lang", langKey);
    document.cookie = `gvp_lang=${langKey}; path=/; max-age=31536000; SameSite=Lax`;
  } catch (e) {
    // ignore
  }

  if (typeof window !== "undefined" && window.GVP_TRANSLATIONS && window.GVP_TRANSLATIONS[langKey]) {
    translations = window.GVP_TRANSLATIONS[langKey];
    applyTranslations();
  } else {
    initLanguage();
  }

  document.dispatchEvent(new CustomEvent("gvp:languagechange", { detail: { lang: langKey } }));
}

function t(key) {
  return (translations && translations[key]) || key;
}

function getDeptLocalizedName(dept) {
  if (!dept) return "";
  if (currentLang === "gu") return dept.nameGu || dept.nameEn;
  if (currentLang === "hi") return dept.nameHi || dept.nameEn;
  return dept.nameEn;
}

function getPriorityLabel(priority) {
  const p = (priority || "").toLowerCase();
  if (p === "low") return t("priority_low");
  if (p === "high") return t("priority_high");
  if (p === "emergency" || p === "urgent") return "EMERGENCY";
  if (p === "normal") return "Normal";
  return t("priority_medium");
}

function getStatusLabel(status) {
  const s = (status || "").toLowerCase();
  if (s === "assigned") return t("status_assigned");
  if (s === "in progress" || s === "in_progress" || s === "progress") return t("status_progress");
  if (s === "resolved") return t("status_resolved");
  if (s === "rejected") return t("status_rejected");
  return t("status_pending");
}

function applyTranslations() {
  if (document.documentElement) {
    document.documentElement.lang = currentLang;
  }

  document.querySelectorAll("[data-i18n]").forEach((el) => {
    const key = el.getAttribute("data-i18n");
    if (translations[key]) {
      if (el.tagName === "INPUT" || el.tagName === "TEXTAREA") {
        if (el.type === "button" || el.type === "submit" || el.type === "reset") {
          el.value = translations[key];
        } else {
          el.placeholder = translations[key];
        }
      } else {
        el.textContent = translations[key];
      }
    }
  });

  document.querySelectorAll("[data-i18n-placeholder]").forEach((el) => {
    const key = el.getAttribute("data-i18n-placeholder");
    if (translations[key]) el.placeholder = translations[key];
  });

  document.querySelectorAll("[data-i18n-title]").forEach((el) => {
    const key = el.getAttribute("data-i18n-title");
    if (translations[key]) el.title = translations[key];
  });

  document.querySelectorAll("[data-i18n-html]").forEach((el) => {
    const key = el.getAttribute("data-i18n-html");
    if (translations[key]) el.innerHTML = translations[key];
  });

  document.querySelectorAll("[data-i18n-value]").forEach((el) => {
    const key = el.getAttribute("data-i18n-value");
    if (translations[key]) el.value = translations[key];
  });

  document.querySelectorAll(".lang-btn").forEach((btn) => {
    const btnLang = btn.getAttribute("data-lang");
    const isDarkContext = btn.closest(".gvp-topbar, .bg-dark, .navbar-dark");
    if (btnLang === currentLang) {
      btn.classList.add("active");
      if (isDarkContext) {
        btn.classList.add("btn-light", "text-dark", "fw-bold");
        btn.classList.remove("btn-outline-light", "btn-outline-secondary", "btn-primary");
      } else {
        btn.classList.add("btn-primary", "text-white", "fw-bold");
        btn.classList.remove("btn-outline-secondary", "btn-outline-light", "btn-light");
      }
    } else {
      btn.classList.remove("active", "btn-light", "text-dark", "btn-primary", "fw-bold");
      if (isDarkContext) {
        btn.classList.add("btn-outline-light");
        btn.classList.remove("btn-outline-secondary");
      } else {
        btn.classList.add("btn-outline-secondary");
        btn.classList.remove("btn-outline-light");
      }
    }
  });

  if (window.__lastTrackedComplaint) {
    const container = document.getElementById("trackResultsContainer");
    if (container) {
      container.innerHTML = window.__lastTrackedComplaint.map((c) => renderComplaintTrackingCard(c)).join("");
    }
  }
}

/* ===================== Auth-aware Navigation ===================== */

async function refreshAuthNav() {
  const authArea = document.getElementById("navAuthArea");
  if (!authArea) return;

  const user = await getCurrentUser();
  if (!user) return;

  const dashboardHref = user.role === "ADMIN" ? "/admin-dashboard.html" : "/dashboard.html";
  const firstName = (user.fullName || "User").split(" ")[0];
  authArea.innerHTML = `
    <a href="${dashboardHref}" class="btn btn-outline-primary btn-sm fw-semibold">
      <i class="bi bi-speedometer2 me-1"></i> ${escapeHtml(firstName)}
    </a>
    <button type="button" onclick="handleLogout()" class="btn btn-gvp-primary btn-sm">
      <i class="bi bi-box-arrow-right me-1"></i> ${escapeHtml(t("nav_logout"))}
    </button>`;
}

async function handleLogout() {
  clearStoredToken();
  try {
    await apiRequest("/api/auth/logout", { method: "POST" });
  } catch (e) {
    // ignore
  }
  window.location.href = "/";
}

/* ===================== Global UI Bindings ===================== */

function bindGlobalEvents() {
  document.querySelectorAll("[data-action='logout']").forEach((el) =>
    el.addEventListener("click", (e) => {
      e.preventDefault();
      handleLogout();
    })
  );

  const registerForm = document.getElementById("registerForm");
  if (registerForm) {
    registerForm.addEventListener("submit", handleRegisterSubmit);
    loadRegisterDepartmentOptions();
  }

  const otpForm = document.getElementById("registerOtpForm");
  if (otpForm) otpForm.addEventListener("submit", handleVerifyRegistrationOtp);

  const resendRegBtn = document.getElementById("resendRegisterOtpBtn");
  if (resendRegBtn) resendRegBtn.addEventListener("click", handleResendRegistrationOtp);

  const loginForm = document.getElementById("loginForm");
  if (loginForm) loginForm.addEventListener("submit", handleLoginSubmit);

  const forgotEmailForm = document.getElementById("forgotEmailForm");
  if (forgotEmailForm) forgotEmailForm.addEventListener("submit", handleForgotPasswordEmail);

  const forgotOtpForm = document.getElementById("forgotOtpForm");
  if (forgotOtpForm) forgotOtpForm.addEventListener("submit", handleForgotPasswordOtp);

  const resendForgotBtn = document.getElementById("resendForgotOtpBtn");
  if (resendForgotBtn) resendForgotBtn.addEventListener("click", handleResendForgotOtp);

  const forgotBackBtn = document.getElementById("forgotBackToEmailBtn");
  if (forgotBackBtn) {
    forgotBackBtn.addEventListener("click", () => {
      document.getElementById("forgotStepOtp")?.classList.add("d-none");
      document.getElementById("forgotStepEmail")?.classList.remove("d-none");
    });
  }

  const resetPasswordForm = document.getElementById("resetPasswordForm");
  if (resetPasswordForm) resetPasswordForm.addEventListener("submit", handleResetPassword);

  const complaintForm = document.getElementById("complaintRegisterForm");
  if (complaintForm) {
    complaintForm.addEventListener("submit", handleComplaintSubmission);
    prefillComplaintUserInfo();
    loadDepartmentOptions("departmentCodeSelect", "otherDepartmentWrap", "otherDepartmentInput");
    initMediaUploadZones();
    bindComplaintLocationSync();
    const descEl = document.getElementById("complaintDescription");
    const wcEl = document.getElementById("descriptionWordCount");
    if (descEl && wcEl) {
      const updateWordCount = () => {
        const wc = countWords(descEl.value);
        wcEl.textContent = `${wc} / ${MIN_DESCRIPTION_WORDS} words minimum`;
        wcEl.className = wc >= MIN_DESCRIPTION_WORDS ? "form-text text-success fw-semibold" : "form-text text-muted";
      };
      descEl.addEventListener("input", updateWordCount);
      updateWordCount();
    }
  }

  const trackForm = document.getElementById("trackComplaintForm");
  if (trackForm) trackForm.addEventListener("submit", handleTrackSearch);

  const profileForm = document.getElementById("profileForm");
  if (profileForm) profileForm.addEventListener("submit", handleProfileUpdate);

  const passwordForm = document.getElementById("changePasswordForm");
  if (passwordForm) passwordForm.addEventListener("submit", handleChangePassword);

  const contactForm = document.getElementById("contactForm");
  if (contactForm) contactForm.addEventListener("submit", handleContactSubmit);

  if (document.getElementById("publicStatResolved")) {
    loadPublicStats();
  }

  if (document.getElementById("departmentsGrid")) {
    loadPublicDepartmentsGrid();
  }

  if (document.getElementById("userDashboardContainer")) {
    renderUserDashboard();
  }

  if (document.getElementById("adminDashboardContainer")) {
    guardAdminPageThenRender();
  }

  if (document.getElementById("profilePageContainer")) {
    loadProfile();
  }

  document.addEventListener("gvp:languagechange", () => {
    refreshAuthNav();
    if (document.getElementById("departmentCodeSelect")) {
      loadDepartmentOptions("departmentCodeSelect", "otherDepartmentWrap", "otherDepartmentInput");
    }
    if (document.getElementById("registerDepartmentSelect")) {
      loadRegisterDepartmentOptions();
    }
    if (document.getElementById("departmentsGrid")) {
      loadPublicDepartmentsGrid();
    }
    if (document.getElementById("userDashboardContainer")) {
      renderUserDashboard();
    }
    if (document.getElementById("adminDashboardContainer") && adminComplaintsCache.length >= 0) {
      refreshAdminLocalizedViews();
    }
  });
}

/* ===================== Public Stats & Departments ===================== */

async function loadPublicStats() {
  try {
    const stats = await apiRequest("/api/public/stats");
    setTextIfExists("publicStatResolved", stats.resolvedComplaints);
    setTextIfExists("publicStatDepts", stats.activeDepartments);
    setTextIfExists("publicStatHostels", stats.campusHostels);
  } catch (e) {
    // keep default placeholders if unreachable
  }
}

async function loadPublicDepartmentsGrid() {
  const grid = document.getElementById("departmentsGrid");
  if (!grid) return;
  try {
    const departments = await apiRequest("/api/departments");
    if (!departments || departments.length === 0) {
      grid.innerHTML = `<div class="col-12 text-center py-4 text-muted">${escapeHtml(t("table_no_data"))}</div>`;
      return;
    }
    grid.innerHTML = departments
      .map((dept) => {
        const displayName = getDeptLocalizedName(dept);
        const adminInfo = dept.adminName
          ? `<div class="small text-muted mb-3"><i class="bi bi-person-badge me-1"></i> ${escapeHtml(dept.adminName)}</div>`
          : "";
        return `
          <div class="col-md-4 col-sm-6">
            <div class="gvp-card p-4 text-center h-100 d-flex flex-column justify-content-between">
              <div>
                <i class="bi bi-building fs-1 text-primary mb-2 d-block"></i>
                <h5 class="fw-bold mb-1">${escapeHtml(displayName)}</h5>
                <div class="small text-secondary mb-2">${escapeHtml(dept.code)}</div>
                ${adminInfo}
              </div>
              <a href="/complaint.html?dept=${encodeURIComponent(dept.code)}" class="btn btn-sm btn-gvp-outline mt-2">${escapeHtml(t("btn_report_issue"))}</a>
            </div>
          </div>`;
      })
      .join("");
  } catch (err) {
    grid.innerHTML = `<div class="col-12 text-center py-4 text-danger">${escapeHtml(err.message)}</div>`;
  }
}

/* ===================== Contact Form ===================== */

async function handleContactSubmit(e) {
  e.preventDefault();
  const form = e.target;
  const alertBox = document.getElementById("contactAlert");
  const submitBtn = form.querySelector("button[type='submit']");

  const payload = {
    fullName: form.fullName.value.trim(),
    email: form.email.value.trim(),
    phone: form.phone ? form.phone.value.trim() : "",
    subject: form.subject.value.trim(),
    message: form.message.value.trim(),
  };

  try {
    if (submitBtn) submitBtn.disabled = true;
    const data = await apiJson("/api/contact", "POST", payload);
    showAlert(alertBox, data.message || t("msg_contact_success"), "success");
    form.reset();
  } catch (err) {
    showAlert(alertBox, err.message);
  } finally {
    if (submitBtn) submitBtn.disabled = false;
  }
}

/* ===================== Registration + OTP ===================== */

const GVP_UNIVERSITY_EMAIL_REGEX = /^[0-9]{12}\.gvp@gujaratvidyapith\.org$/i;
const MIN_DESCRIPTION_WORDS = 50;

function countWords(text) {
  if (!text || !text.trim()) return 0;
  return text.trim().split(/\s+/).length;
}

let pendingRegistrationEmail = "";

async function loadRegisterDepartmentOptions() {
  const select = document.getElementById("registerDepartmentSelect");
  if (!select) return;
  const currentVal = select.value;
  select.innerHTML = `<option value="">${escapeHtml(t("register_dept_select"))}</option>`;
  try {
    const departments = await apiRequest("/api/departments");
    departments.forEach((dept) => {
      const opt = document.createElement("option");
      opt.value = dept.nameEn;
      opt.textContent = getDeptLocalizedName(dept);
      select.appendChild(opt);
    });
    const otherOpt = document.createElement("option");
    otherOpt.value = "Other";
    otherOpt.textContent = t("complaint_department_other_option");
    select.appendChild(otherOpt);
    if (currentVal) select.value = currentVal;
  } catch (e) {
    // ignore
  }
}

async function handleRegisterSubmit(e) {
  e.preventDefault();
  const form = e.target;
  const alertBox = document.getElementById("registerAlert");
  const submitBtn = form.querySelector("button[type='submit']");

  const payload = {
    fullName: form.fullName.value.trim(),
    email: form.email.value.trim(),
    mobile: form.mobile.value.trim(),
    gender: form.gender.value,
    password: form.password.value,
    confirmPassword: form.confirmPassword.value,
    role: form.role.value,
    department: form.department ? form.department.value : "",
    hostel: form.hostel ? form.hostel.value : "",
    address: form.address ? form.address.value.trim() : "",
  };

  if (!GVP_UNIVERSITY_EMAIL_REGEX.test(payload.email)) {
    showAlert(
      alertBox,
      "Please enter a valid official Gujarat Vidyapith university email address (e.g. 250160450054.gvp@gujaratvidyapith.org)."
    );
    return;
  }

  if (payload.password !== payload.confirmPassword) {
    showAlert(alertBox, t("msg_password_mismatch"));
    return;
  }

  try {
    if (submitBtn) submitBtn.disabled = true;
    const data = await apiJson("/api/auth/register", "POST", payload);
    pendingRegistrationEmail = payload.email;
    showAlert(alertBox, data.message, "success");

    const otpEmailLabel = document.getElementById("otpEmailLabel");
    if (otpEmailLabel) otpEmailLabel.textContent = payload.email;

    const otpModalEl = document.getElementById("registerOtpModal");
    if (otpModalEl) {
      const modal = new bootstrap.Modal(otpModalEl);
      modal.show();
    }
  } catch (err) {
    showAlert(alertBox, err.message);
  } finally {
    if (submitBtn) submitBtn.disabled = false;
  }
}

async function handleResendRegistrationOtp() {
  const alertBox = document.getElementById("registerOtpAlert");
  const btn = document.getElementById("resendRegisterOtpBtn");
  if (!pendingRegistrationEmail) return;

  try {
    if (btn) btn.disabled = true;
    const data = await apiJson("/api/auth/resend-registration-otp", "POST", {
      email: pendingRegistrationEmail,
    });
    showAlert(alertBox, data.message || t("msg_otp_sent"), "success");
  } catch (err) {
    showAlert(alertBox, err.message);
  } finally {
    if (btn) btn.disabled = false;
  }
}

async function handleVerifyRegistrationOtp(e) {
  e.preventDefault();
  const form = e.target;
  const alertBox = document.getElementById("registerOtpAlert");
  const submitBtn = form.querySelector("button[type='submit']");

  try {
    if (submitBtn) submitBtn.disabled = true;
    const data = await apiJson("/api/auth/verify-registration", "POST", {
      email: pendingRegistrationEmail,
      otp: form.otp.value.trim(),
    });
    if (data.token) {
      storeToken(data.token, false);
    }
    showAlert(alertBox, data.message, "success");
    setTimeout(() => {
      window.location.href = data.redirect || "/dashboard.html";
    }, 800);
  } catch (err) {
    showAlert(alertBox, err.message);
  } finally {
    if (submitBtn) submitBtn.disabled = false;
  }
}

/* ===================== Login ===================== */

async function handleLoginSubmit(e) {
  e.preventDefault();
  const form = e.target;
  const alertBox = document.getElementById("loginAlert");
  const submitBtn = form.querySelector("button[type='submit']");
  const rememberMe = !!(form["remember-me"] && form["remember-me"].checked);
  const adminOnly = form.dataset.adminOnly === "true";

  try {
    if (submitBtn) submitBtn.disabled = true;
    const data = await apiJson("/api/auth/login", "POST", {
      username: form.username.value.trim(),
      password: form.password.value,
      rememberMe,
    });

    if (adminOnly && (!data.user || data.user.role !== "ADMIN")) {
      clearStoredToken();
      try {
        await apiRequest("/api/auth/logout", { method: "POST" });
      } catch (_) {}
      showAlert(alertBox, t("msg_admin_required"));
      return;
    }

    if (data.token) {
      storeToken(data.token, rememberMe);
    }
    window.location.href = data.redirect || "/dashboard.html";
  } catch (err) {
    showAlert(alertBox, err.message);
  } finally {
    if (submitBtn) submitBtn.disabled = false;
  }
}

/* ===================== Forgot Password ===================== */

let forgotPasswordEmail = "";

async function handleForgotPasswordEmail(e) {
  e.preventDefault();
  const form = e.target;
  const alertBox = document.getElementById("forgotAlert");
  const submitBtn = form.querySelector("button[type='submit']");

  try {
    if (submitBtn) submitBtn.disabled = true;
    forgotPasswordEmail = form.email.value.trim();
    const data = await apiJson("/api/auth/forgot-password", "POST", { email: forgotPasswordEmail });
    showAlert(alertBox, data.message, "success");
    document.getElementById("forgotStepEmail").classList.add("d-none");
    document.getElementById("forgotStepOtp").classList.remove("d-none");
  } catch (err) {
    showAlert(alertBox, err.message);
  } finally {
    if (submitBtn) submitBtn.disabled = false;
  }
}

async function handleResendForgotOtp() {
  const alertBox = document.getElementById("forgotAlert");
  const btn = document.getElementById("resendForgotOtpBtn");
  if (!forgotPasswordEmail) return;

  try {
    if (btn) btn.disabled = true;
    const data = await apiJson("/api/auth/forgot-password", "POST", { email: forgotPasswordEmail });
    showAlert(alertBox, data.message || t("msg_otp_sent"), "success");
  } catch (err) {
    showAlert(alertBox, err.message);
  } finally {
    if (btn) btn.disabled = false;
  }
}

async function handleForgotPasswordOtp(e) {
  e.preventDefault();
  const form = e.target;
  const alertBox = document.getElementById("forgotAlert");
  const submitBtn = form.querySelector("button[type='submit']");

  try {
    if (submitBtn) submitBtn.disabled = true;
    await apiJson("/api/auth/verify-reset-otp", "POST", {
      email: forgotPasswordEmail,
      otp: form.otp.value.trim(),
    });
    document.getElementById("resetOtpHidden").value = form.otp.value.trim();
    document.getElementById("forgotStepOtp").classList.add("d-none");
    document.getElementById("forgotStepReset").classList.remove("d-none");
    showAlert(alertBox, t("msg_otp_verified"), "success");
  } catch (err) {
    showAlert(alertBox, err.message);
  } finally {
    if (submitBtn) submitBtn.disabled = false;
  }
}

async function handleResetPassword(e) {
  e.preventDefault();
  const form = e.target;
  const alertBox = document.getElementById("forgotAlert");
  const submitBtn = form.querySelector("button[type='submit']");

  const newPassword = form.newPassword.value;
  const confirmPassword = form.confirmNewPassword.value;
  if (newPassword !== confirmPassword) {
    showAlert(alertBox, t("msg_password_mismatch"));
    return;
  }

  try {
    if (submitBtn) submitBtn.disabled = true;
    const data = await apiJson("/api/auth/reset-password", "POST", {
      email: forgotPasswordEmail,
      otp: document.getElementById("resetOtpHidden").value,
      newPassword,
    });
    showAlert(alertBox, data.message, "success");
    setTimeout(() => {
      window.location.href = "/login.html";
    }, 1200);
  } catch (err) {
    showAlert(alertBox, err.message);
  } finally {
    if (submitBtn) submitBtn.disabled = false;
  }
}

/* ===================== Department Master List ===================== */

async function loadDepartmentOptions(selectId, otherWrapId, otherInputId) {
  const select = document.getElementById(selectId);
  if (!select) return;

  const params = new URLSearchParams(window.location.search);
  const preselectDept = params.get("dept");
  const currentVal = select.value || preselectDept || "";

  select.innerHTML = `<option value="">${escapeHtml(t("complaint_department_placeholder"))}</option>`;

  let departments = [];
  try {
    departments = await apiRequest("/api/departments");
  } catch (err) {
    console.error("Failed to load department list:", err);
  }

  departments.forEach((dept) => {
    const opt = document.createElement("option");
    opt.value = dept.code;
    opt.textContent = getDeptLocalizedName(dept);
    select.appendChild(opt);
  });

  const otherOpt = document.createElement("option");
  otherOpt.value = "OTHER";
  otherOpt.textContent = t("complaint_department_other_option");
  select.appendChild(otherOpt);

  if (currentVal) {
    select.value = currentVal;
  }

  const otherWrap = document.getElementById(otherWrapId);
  const otherInput = document.getElementById(otherInputId);
  const toggleOther = () => {
    const isOther = select.value === "OTHER";
    if (otherWrap) otherWrap.classList.toggle("d-none", !isOther);
    if (otherInput) otherInput.required = isOther;
  };
  toggleOther();

  if (!select.dataset.bound) {
    select.dataset.bound = "true";
    select.addEventListener("change", toggleOther);
  }
}

/* ===================== Complaint Submission & Media ===================== */

let cachedComplaintUser = null;

async function prefillComplaintUserInfo() {
  const user = await getCurrentUser();
  if (!user) {
    window.location.href = "/login.html";
    return;
  }
  cachedComplaintUser = user;
  applyComplaintUserInfo(user);
}

function applyComplaintUserInfo(user) {
  if (!user) return;
  const nameEl = document.getElementById("complaintFullName");
  const emailEl = document.getElementById("complaintEmail");
  const mobileEl = document.getElementById("complaintMobile");
  const roleEl = document.getElementById("complaintRole");
  if (nameEl) nameEl.value = user.fullName || "";
  if (emailEl) emailEl.value = user.email || "";
  if (mobileEl) mobileEl.value = user.mobile || "";
  if (roleEl) roleEl.value = user.campusRole || user.role || "";
}

function bindComplaintLocationSync() {
  const form = document.getElementById("complaintRegisterForm");
  if (!form || !form.locationType) return;
  const deptSelect = document.getElementById("departmentCodeSelect");
  const syncReq = () => {
    const loc = form.locationType.value;
    if (deptSelect) {
      deptSelect.required = loc === "Academic Department" || loc === "University";
    }
  };
  syncReq();
  form.locationType.addEventListener("change", syncReq);
}

function initMediaUploadZones() {
  setupSingleUploadZone("photo", "photoInput", "photoUploadZone", "photoFileName", "clearPhotoBtn", MAX_PHOTO_BYTES, "image/");
  setupSingleUploadZone("video", "videoInput", "videoUploadZone", "videoFileName", "clearVideoBtn", MAX_VIDEO_BYTES, "video/");
}

function setupSingleUploadZone(kind, inputId, zoneId, labelId, clearBtnId, maxBytes, mimePrefix) {
  const input = document.getElementById(inputId);
  const zone = document.getElementById(zoneId);
  if (!input || !zone) return;

  const updatePreview = (file) => {
    const label = document.getElementById(labelId);
    const clearBtn = document.getElementById(clearBtnId);
    const alertBox = document.getElementById("complaintAlert");

    if (!file) {
      if (label) {
        label.textContent = "";
        label.classList.add("d-none");
      }
      if (clearBtn) clearBtn.classList.add("d-none");
      return;
    }

    if (!file.type || !file.type.toLowerCase().startsWith(mimePrefix)) {
      showAlert(alertBox, kind === "photo" ? t("msg_invalid_photo_type") : t("msg_invalid_video_type"));
      input.value = "";
      updatePreview(null);
      return;
    }

    if (file.size > maxBytes) {
      showAlert(alertBox, kind === "photo" ? t("msg_photo_too_large") : t("msg_video_too_large"));
      input.value = "";
      updatePreview(null);
      return;
    }

    const sizeMb = (file.size / (1024 * 1024)).toFixed(2);
    if (label) {
      label.textContent = `${file.name} (${sizeMb} MB)`;
      label.classList.remove("d-none");
    }
    if (clearBtn) clearBtn.classList.remove("d-none");
  };

  input.addEventListener("change", () => updatePreview(input.files[0]));

  zone.addEventListener("dragover", (e) => {
    e.preventDefault();
    zone.classList.add("dragover");
  });
  zone.addEventListener("dragleave", () => zone.classList.remove("dragover"));
  zone.addEventListener("drop", (e) => {
    e.preventDefault();
    zone.classList.remove("dragover");
    if (e.dataTransfer && e.dataTransfer.files && e.dataTransfer.files.length > 0) {
      const dt = new DataTransfer();
      dt.items.add(e.dataTransfer.files[0]);
      input.files = dt.files;
      updatePreview(input.files[0]);
    }
  });
}

function clearMediaInput(kind) {
  if (kind === "photo") {
    const input = document.getElementById("photoInput");
    if (input) input.value = "";
    document.getElementById("photoFileName")?.classList.add("d-none");
    document.getElementById("clearPhotoBtn")?.classList.add("d-none");
  } else {
    const input = document.getElementById("videoInput");
    if (input) input.value = "";
    document.getElementById("videoFileName")?.classList.add("d-none");
    document.getElementById("clearVideoBtn")?.classList.add("d-none");
  }
}

async function handleComplaintSubmission(e) {
  e.preventDefault();
  const form = e.target;
  const alertBox = document.getElementById("complaintAlert");
  const submitBtn = form.querySelector("button[type='submit']");
  if (alertBox) alertBox.innerHTML = "";

  if (!form.checkValidity()) {
    form.classList.add("was-validated");
    showAlert(alertBox, t("msg_fill_required_fields"));
    return;
  }

  if (countWords(form.description.value) < MIN_DESCRIPTION_WORDS) {
    showAlert(
      alertBox,
      "Complaint description must contain at least 50 words. Please provide sufficient details about your issue."
    );
    form.description.focus();
    return;
  }

  const photoInput = document.getElementById("photoInput");
  if (photoInput && photoInput.files[0] && photoInput.files[0].size > MAX_PHOTO_BYTES) {
    showAlert(alertBox, t("msg_photo_too_large"));
    return;
  }
  const videoInput = document.getElementById("videoInput");
  if (videoInput && videoInput.files[0] && videoInput.files[0].size > MAX_VIDEO_BYTES) {
    showAlert(alertBox, t("msg_video_too_large"));
    return;
  }

  const formData = new FormData();
  formData.append("title", form.title.value.trim());
  formData.append("category", form.category.value);
  formData.append("categoryName", form.category.options[form.category.selectedIndex].text);
  formData.append("locationType", form.locationType.value);
  formData.append("building", form.building.value.trim());
  formData.append("floor", form.floor.value.trim());
  formData.append("room", form.room.value.trim());
  formData.append("departmentCode", form.departmentCode ? form.departmentCode.value : "");
  formData.append("otherDepartmentDescription", form.otherDepartmentDescription ? form.otherDepartmentDescription.value.trim() : "");
  formData.append("hostel", form.hostel ? form.hostel.value : "");
  formData.append("description", form.description.value.trim());
  const isEmergencyChecked = !!(form.isEmergency && form.isEmergency.checked);
  formData.append("isEmergency", isEmergencyChecked ? "true" : "false");

  if (photoInput && photoInput.files[0]) formData.append("photo", photoInput.files[0]);
  if (videoInput && videoInput.files[0]) formData.append("video", videoInput.files[0]);

  try {
    if (submitBtn) submitBtn.disabled = true;
    const complaint = await apiRequest("/api/complaints", { method: "POST", body: formData });

    const successModal = document.getElementById("complaintSuccessModal");
    if (successModal) {
      document.getElementById("newComplaintIdDisplay").textContent = complaint.ticketId;
      const trackLink = document.getElementById("trackNewComplaintLink");
      if (trackLink) trackLink.href = `/track.html?id=${encodeURIComponent(complaint.ticketId)}`;
      const modal = new bootstrap.Modal(successModal);
      modal.show();
    } else {
      alert(`${t("msg_complaint_submitted")} ${complaint.ticketId}`);
      window.location.href = `/track.html?id=${encodeURIComponent(complaint.ticketId)}`;
    }
    form.reset();
    form.classList.remove("was-validated");
    const wcEl = document.getElementById("descriptionWordCount");
    if (wcEl) {
      wcEl.textContent = `0 / ${MIN_DESCRIPTION_WORDS} words minimum`;
      wcEl.className = "form-text text-muted";
    }
    clearMediaInput("photo");
    clearMediaInput("video");
    document.getElementById("otherDepartmentWrap")?.classList.add("d-none");
    applyComplaintUserInfo(cachedComplaintUser);
  } catch (err) {
    showAlert(alertBox, err.message);
  } finally {
    if (submitBtn) submitBtn.disabled = false;
  }
}

/* ===================== Track Complaint ===================== */

function quickTrack() {
  const input = document.getElementById("quickTrackId");
  if (!input) return;
  const id = input.value.trim();
  if (!id) {
    input.focus();
    return;
  }
  window.location.href = `/track.html?id=${encodeURIComponent(id)}`;
}

async function handleTrackSearch(e) {
  if (e) e.preventDefault();
  const query = document.getElementById("trackQueryInput").value.trim();
  if (!query) return;

  const resultContainer = document.getElementById("trackResultsContainer");
  if (!resultContainer) return;

  resultContainer.innerHTML = `<div class="text-center py-4 text-muted">${escapeHtml(t("loading_text"))}</div>`;

  const user = await getCurrentUser();
  if (!user) {
    resultContainer.innerHTML = `
      <div class="alert alert-warning text-center p-4">
        <i class="bi bi-lock-fill fs-2 mb-2 d-block"></i>
        <h5>${escapeHtml(t("track_login_required_title"))}</h5>
        <p class="mb-2">${escapeHtml(t("track_login_prompt"))}</p>
        <a href="/login.html" class="btn btn-gvp-primary btn-sm">${escapeHtml(t("nav_login"))}</a>
      </div>`;
    return;
  }

  try {
    const found = await apiRequest(`/api/complaints/search?query=${encodeURIComponent(query)}`);
    if (!found || found.length === 0) {
      window.__lastTrackedComplaint = null;
      resultContainer.innerHTML = `
        <div class="alert alert-warning text-center p-4">
          <i class="bi bi-exclamation-triangle-fill fs-2 mb-2 d-block"></i>
          <h5>${escapeHtml(t("track_not_found_title"))}</h5>
          <p class="mb-0">${escapeHtml(t("track_not_found_desc"))}</p>
        </div>`;
      return;
    }
    window.__lastTrackedComplaint = found;
    resultContainer.innerHTML = found.map((c) => renderComplaintTrackingCard(c)).join("");
  } catch (err) {
    window.__lastTrackedComplaint = null;
    resultContainer.innerHTML = `<div class="alert alert-danger text-center p-4">${escapeHtml(err.message)}</div>`;
  }
}

function renderComplaintTrackingCard(c) {
  const rawStatus = (c.status || "").toLowerCase();
  const isRejected = rawStatus === "rejected";
  const steps = isRejected
    ? [t("timeline_submitted"), t("status_rejected")]
    : [t("timeline_submitted"), t("timeline_assigned"), t("timeline_progress"), t("timeline_resolved")];

  let currentIdx = 0;
  if (isRejected) currentIdx = 1;
  else if (rawStatus === "assigned") currentIdx = 1;
  else if (rawStatus === "in progress" || rawStatus === "progress") currentIdx = 2;
  else if (rawStatus === "resolved") currentIdx = 3;

  const submittedDate = formatDateTime(c.submittedAt);
  const deptDisplay = c.department
    ? c.department + (c.otherDepartmentDescription ? ` (${c.otherDepartmentDescription})` : "")
    : "";

  const timelineItems = Array.isArray(c.timeline) ? c.timeline : [];

  const isEmergency = Boolean(c.isEmergency) || (c.priority || "").toLowerCase() === "emergency";

  return `
    <div class="gvp-card p-4 mb-4 ${isEmergency ? "border border-danger border-2" : ""}">
      <div class="d-flex justify-content-between align-items-center flex-wrap gap-2 mb-3">
        <div>
          <span class="badge bg-secondary me-2">${escapeHtml(c.ticketId)}</span>
          ${
            isEmergency
              ? `<span class="badge bg-danger text-white fw-bold me-2">EMERGENCY</span>`
              : `<span class="badge ${getPriorityBadgeClass(c.priority)} me-2">${escapeHtml(getPriorityLabel(c.priority || "Normal"))}</span>`
          }
        </div>
        <span class="badge ${getStatusBadgeClass(c.status)} fs-6">${escapeHtml(getStatusLabel(c.status))}</span>
      </div>
      <h4 class="fw-bold text-dark mb-2">${escapeHtml(c.title)}</h4>
      <p class="text-muted mb-3">
        <i class="bi bi-geo-alt-fill text-danger me-1"></i>
        ${escapeHtml(c.locationType)} - ${escapeHtml(c.building)}
        (${escapeHtml(t("complaint_floor_label"))}: ${escapeHtml(c.floor || "-")}, ${escapeHtml(t("complaint_room_label"))}: ${escapeHtml(c.room || "-")})
        ${deptDisplay ? `<br/><i class="bi bi-building me-1"></i> <strong>${escapeHtml(t("track_lbl_department"))}</strong> ${escapeHtml(deptDisplay)}` : ""}
        ${c.hostel ? ` | <strong>${escapeHtml(t("track_lbl_hostel"))}</strong> ${escapeHtml(c.hostel)}` : ""}
      </p>

      <div class="timeline-stepper my-4">
        ${steps
          .map((step, idx) => {
            let stateClass = "";
            if (idx < currentIdx) stateClass = "completed";
            else if (idx === currentIdx) stateClass = isRejected ? "active text-danger" : "active";
            return `
              <div class="timeline-step ${stateClass}">
                <div class="timeline-circle">${idx + 1}</div>
                <div class="timeline-label">${escapeHtml(step)}</div>
              </div>`;
          })
          .join("")}
      </div>

      <div class="row g-3 bg-light p-3 rounded-3 border mb-3">
        <div class="col-md-6">
          <p class="mb-1"><strong>${escapeHtml(t("track_lbl_submitted_by"))}</strong> ${escapeHtml(c.fullName)} (${escapeHtml(c.campusRole || c.role || "")})</p>
          <p class="mb-1"><strong>${escapeHtml(t("track_lbl_email"))}</strong> ${escapeHtml(c.email)}</p>
          <p class="mb-0"><strong>${escapeHtml(t("track_lbl_category"))}</strong> ${escapeHtml(c.categoryName || c.category)}</p>
        </div>
        <div class="col-md-6">
          <p class="mb-1"><strong>${escapeHtml(t("track_lbl_date_submitted"))}</strong> ${escapeHtml(submittedDate)}</p>
          <p class="mb-1"><strong>${escapeHtml(t("track_lbl_assigned"))}</strong> ${escapeHtml(c.assignedTo || t("track_pending_assignment"))}</p>
          <p class="mb-0"><strong>${escapeHtml(t("track_lbl_details"))}</strong> ${escapeHtml(c.description)}</p>
        </div>
        ${c.photoUrl || c.videoUrl ? `
          <div class="col-12 d-flex gap-2 flex-wrap">
            ${c.photoUrl ? `<a href="${c.photoUrl}" target="_blank" class="btn btn-sm btn-outline-secondary"><i class="bi bi-image me-1"></i> ${escapeHtml(t("track_btn_photo"))}</a>` : ""}
            ${c.videoUrl ? `<a href="${c.videoUrl}" target="_blank" class="btn btn-sm btn-outline-secondary"><i class="bi bi-camera-video me-1"></i> ${escapeHtml(t("track_btn_video"))}</a>` : ""}
          </div>` : ""}
      </div>

      ${timelineItems.length > 0 ? `
        <div class="border-top pt-3">
          <h6 class="fw-bold text-dark mb-2"><i class="bi bi-clock-history me-1"></i> ${escapeHtml(t("track_history_title"))}</h6>
          <ul class="list-group list-group-flush small">
            ${timelineItems
              .map(
                (item) => `
              <li class="list-group-item px-0 d-flex justify-content-between align-items-start gap-2">
                <div>
                  <span class="badge ${getStatusBadgeClass(item.status)} me-2">${escapeHtml(getStatusLabel(item.status))}</span>
                  <span>${escapeHtml(item.note || "")}</span>
                </div>
                <span class="text-muted text-nowrap">${escapeHtml(formatDateTime(item.createdAt))}</span>
              </li>`
              )
              .join("")}
          </ul>
        </div>` : ""}
    </div>`;
}

/* ===================== User Dashboard ===================== */

async function renderUserDashboard() {
  const container = document.getElementById("userDashboardContainer");
  if (!container) return;

  const user = await getCurrentUser();
  if (!user) {
    window.location.href = "/login.html";
    return;
  }

  const roleLabel = user.role === "ADMIN" ? t("role_admin") : user.campusRole || user.role;
  const welcomeEl = document.getElementById("dashboardWelcome");
  if (welcomeEl) welcomeEl.textContent = `${t("udb_welcome")}, ${user.fullName} (${roleLabel})`;

  try {
    const stats = await apiRequest("/api/complaints/stats");
    setTextIfExists("statTotal", stats.total);
    setTextIfExists("statPending", stats.pending);
    setTextIfExists("statProgress", stats.inProgress);
    setTextIfExists("statResolved", stats.resolved);

    const list = await apiRequest("/api/complaints");
    const tbody = document.getElementById("userComplaintsTbody");
    if (tbody) {
      if (list.length === 0) {
        tbody.innerHTML = `<tr><td colspan="7" class="text-center py-4 text-muted">${escapeHtml(t("msg_no_complaints"))} <a href="/complaint.html">${escapeHtml(t("hero_btn_register"))}</a></td></tr>`;
        return;
      }
      tbody.innerHTML = list
        .map((c) => {
          const isEmergency = Boolean(c.isEmergency) || (c.priority || "").toLowerCase() === "emergency";
          return `
        <tr class="${isEmergency ? "table-danger" : ""}">
          <td><strong>${escapeHtml(c.ticketId)}</strong></td>
          <td>${escapeHtml(c.title)}</td>
          <td><small class="text-muted">${escapeHtml(c.categoryName || c.category)}</small></td>
          <td>${
            isEmergency
              ? `<span class="badge bg-danger text-white fw-bold">EMERGENCY</span>`
              : `<span class="badge ${getPriorityBadgeClass(c.priority)}">${escapeHtml(getPriorityLabel(c.priority || "Normal"))}</span>`
          }</td>
          <td>${escapeHtml(c.building)}${c.department ? `<br/><small class="text-muted">${escapeHtml(c.department)}</small>` : ""}</td>
          <td><span class="badge ${getStatusBadgeClass(c.status)}">${escapeHtml(getStatusLabel(c.status))}</span></td>
          <td>
            <a href="/track.html?id=${encodeURIComponent(c.ticketId)}" class="btn btn-sm btn-outline-primary"><i class="bi bi-eye"></i> ${escapeHtml(t("btn_view"))}</a>
          </td>
        </tr>`;
        })
        .join("");
    }
  } catch (err) {
    const tbody = document.getElementById("userComplaintsTbody");
    if (tbody) {
      tbody.innerHTML = `<tr><td colspan="7" class="text-center py-4 text-danger">${escapeHtml(err.message)}</td></tr>`;
    }
  }
}

/* ===================== Admin Dashboard ===================== */

async function guardAdminPageThenRender() {
  const user = await getCurrentUser();
  if (!user) {
    window.location.href = "/admin-login.html";
    return;
  }
  if (user.role !== "ADMIN") {
    window.location.href = "/dashboard.html";
    return;
  }
  await renderAdminDashboard();
}

let adminComplaintsCache = [];
let adminDepartmentsCache = [];
let adminUsersCache = [];
let adminAdminsCache = [];
let adminContactsCache = [];

async function renderAdminDashboard() {
  const container = document.getElementById("adminDashboardContainer");
  if (!container) return;

  bindAdminSidebarTabs();
  bindAdminFilterControls();

  const deptForm = document.getElementById("departmentForm");
  if (deptForm && !deptForm.dataset.bound) {
    deptForm.dataset.bound = "true";
    deptForm.addEventListener("submit", handleDepartmentSave);
  }

  try {
    const [complaints, departments, admins] = await Promise.all([
      apiRequest("/api/complaints/admin/all"),
      apiRequest("/api/departments?activeOnly=false"),
      apiRequest("/api/admin/admins"),
    ]);

    adminComplaintsCache = complaints || [];
    adminDepartmentsCache = departments || [];
    adminAdminsCache = admins || [];

    const total = adminComplaintsCache.length;
    const pending = adminComplaintsCache.filter((c) => c.status === "Pending").length;
    const progress = adminComplaintsCache.filter((c) => c.status === "Assigned" || c.status === "In Progress").length;
    const resolved = adminComplaintsCache.filter((c) => c.status === "Resolved").length;

    setTextIfExists("adminStatTotal", total);
    setTextIfExists("adminStatPending", pending);
    setTextIfExists("adminStatProgress", progress);
    setTextIfExists("adminStatResolved", resolved);

    populateAdminDepartmentControls();
    applyAdminFiltersAndRender();
    renderAdminCategoriesBreakdown(adminComplaintsCache);
    renderAdminReports(adminComplaintsCache);
    renderAdminDepartmentsTable();
  } catch (err) {
    console.error(err);
    const tbody = document.getElementById("adminComplaintsTbody");
    if (tbody) {
      tbody.innerHTML = `<tr><td colspan="6" class="text-center py-4 text-danger">${escapeHtml(t("msg_load_complaints_failed"))}: ${escapeHtml(err.message)}</td></tr>`;
    }
  }
}

function refreshAdminLocalizedViews() {
  populateAdminDepartmentControls();
  applyAdminFiltersAndRender();
  renderAdminCategoriesBreakdown(adminComplaintsCache);
  renderAdminReports(adminComplaintsCache);
  renderAdminDepartmentsTable();
  if (adminUsersCache.length > 0) renderAdminUsersTable();
  if (adminContactsCache.length > 0) renderAdminContactsTable();
}

function populateAdminDepartmentControls() {
  const filterSelect = document.getElementById("adminDepartmentFilter");
  if (filterSelect) {
    const prev = filterSelect.value || "ALL";
    filterSelect.innerHTML = `<option value="ALL">${escapeHtml(t("adb_all_departments"))}</option>`;
    adminDepartmentsCache.forEach((d) => {
      const opt = document.createElement("option");
      opt.value = d.code;
      opt.textContent = getDeptLocalizedName(d);
      filterSelect.appendChild(opt);
    });
    const otherOpt = document.createElement("option");
    otherOpt.value = "OTHER";
    otherOpt.textContent = t("complaint_department_other_option");
    filterSelect.appendChild(otherOpt);
    filterSelect.value = prev;
  }

  const modalDeptSelect = document.getElementById("modalDepartmentCode");
  if (modalDeptSelect) {
    const prev = modalDeptSelect.value || "";
    modalDeptSelect.innerHTML = `<option value="">${escapeHtml(t("complaint_department_placeholder"))}</option>`;
    adminDepartmentsCache.filter((d) => d.active).forEach((d) => {
      const opt = document.createElement("option");
      opt.value = d.code;
      opt.textContent = getDeptLocalizedName(d);
      modalDeptSelect.appendChild(opt);
    });
    const otherOpt = document.createElement("option");
    otherOpt.value = "OTHER";
    otherOpt.textContent = t("complaint_department_other_option");
    modalDeptSelect.appendChild(otherOpt);
    modalDeptSelect.value = prev;

    if (!modalDeptSelect.dataset.bound) {
      modalDeptSelect.dataset.bound = "true";
      modalDeptSelect.addEventListener("change", () => {
        const isOther = modalDeptSelect.value === "OTHER";
        document.getElementById("modalOtherDepartmentWrap")?.classList.toggle("d-none", !isOther);
      });
    }
  }
}

function bindAdminFilterControls() {
  const searchEl = document.getElementById("adminFilterInput");
  const statusEl = document.getElementById("adminStatusFilter");
  const deptEl = document.getElementById("adminDepartmentFilter");
  const prioEl = document.getElementById("adminPriorityFilter");
  const resetBtn = document.getElementById("adminFilterResetBtn");

  [searchEl, statusEl, deptEl, prioEl].forEach((el) => {
    if (el && !el.dataset.bound) {
      el.dataset.bound = "true";
      el.addEventListener(el.tagName === "INPUT" ? "input" : "change", applyAdminFiltersAndRender);
    }
  });

  if (resetBtn && !resetBtn.dataset.bound) {
    resetBtn.dataset.bound = "true";
    resetBtn.addEventListener("click", () => {
      if (searchEl) searchEl.value = "";
      if (statusEl) statusEl.value = "ALL";
      if (deptEl) deptEl.value = "ALL";
      if (prioEl) prioEl.value = "ALL";
      applyAdminFiltersAndRender();
    });
  }
}

function getFilteredAdminComplaints() {
  const term = (document.getElementById("adminFilterInput")?.value || "").trim().toLowerCase();
  const status = document.getElementById("adminStatusFilter")?.value || "ALL";
  const dept = document.getElementById("adminDepartmentFilter")?.value || "ALL";
  const prio = document.getElementById("adminPriorityFilter")?.value || "ALL";

  return adminComplaintsCache.filter((c) => {
    if (status !== "ALL" && c.status !== status) return false;
    if (dept !== "ALL" && c.departmentCode !== dept) return false;
    if (prio !== "ALL" && c.priority !== prio) return false;
    if (term) {
      const hay = `${c.ticketId || ""} ${c.email || ""} ${c.title || ""} ${c.categoryName || ""} ${c.building || ""} ${c.fullName || ""}`.toLowerCase();
      if (!hay.includes(term)) return false;
    }
    return true;
  });
}

function applyAdminFiltersAndRender() {
  renderAdminComplaintsTable(getFilteredAdminComplaints());
}

async function exportAdminExcel() {
  const params = new URLSearchParams();
  const term = (document.getElementById("adminFilterInput")?.value || "").trim();
  const status = document.getElementById("adminStatusFilter")?.value || "ALL";
  const dept = document.getElementById("adminDepartmentFilter")?.value || "ALL";
  const prio = document.getElementById("adminPriorityFilter")?.value || "ALL";

  if (term) params.set("query", term);
  if (status !== "ALL") params.set("status", status);
  if (dept !== "ALL") params.set("departmentCode", dept);
  if (prio !== "ALL") params.set("priority", prio);

  const token = getStoredToken();
  try {
    const res = await fetch(`/api/complaints/admin/export/excel?${params.toString()}`, {
      credentials: "same-origin",
      headers: token ? { Authorization: `Bearer ${token}` } : {},
    });
    if (!res.ok) throw new Error(`${t("msg_request_failed")} (${res.status})`);
    const blob = await res.blob();
    const url = window.URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = "mari-fariyaad-complaints-report.xlsx";
    document.body.appendChild(a);
    a.click();
    a.remove();
    window.URL.revokeObjectURL(url);
  } catch (err) {
    showAlert(document.getElementById("adminGlobalAlert"), err.message);
  }
}

function groupComplaintsBy(list, keyFn) {
  const groups = {};
  list.forEach((c) => {
    const key = keyFn(c) || t("label_uncategorized");
    if (!groups[key]) groups[key] = { total: 0, Pending: 0, ProgressGroup: 0, Resolved: 0, Rejected: 0 };
    const g = groups[key];
    g.total++;
    if (c.status === "Pending") g.Pending++;
    else if (c.status === "Assigned" || c.status === "In Progress") g.ProgressGroup++;
    else if (c.status === "Resolved") g.Resolved++;
    else if (c.status === "Rejected") g.Rejected++;
  });
  return groups;
}

function renderAdminCategoriesBreakdown(list) {
  const tbody = document.getElementById("adminCategoriesTbody");
  if (!tbody) return;
  const groups = groupComplaintsBy(list, (c) => c.categoryName || c.category);
  const keys = Object.keys(groups).sort((a, b) => groups[b].total - groups[a].total);

  if (keys.length === 0) {
    tbody.innerHTML = `<tr><td colspan="6" class="text-center py-4 text-muted">${escapeHtml(t("msg_no_complaints"))}</td></tr>`;
    return;
  }

  tbody.innerHTML = keys
    .map((key) => {
      const g = groups[key];
      return `
        <tr style="cursor:pointer" onclick="filterAdminDashboardAndSwitchTab('${escapeHtml(key)}')">
          <td><strong>${escapeHtml(key)}</strong></td>
          <td>${g.total}</td>
          <td>${g.Pending}</td>
          <td>${g.ProgressGroup}</td>
          <td>${g.Resolved}</td>
          <td>${g.Rejected}</td>
        </tr>`;
    })
    .join("");
}

function renderAdminReports(list) {
  const summaryEl = document.getElementById("adminReportStatusSummary");
  if (summaryEl) {
    const total = list.length;
    const resolved = list.filter((c) => c.status === "Resolved").length;
    const rejected = list.filter((c) => c.status === "Rejected").length;
    const openCount = total - resolved - rejected;
    const resolutionRate = total > 0 ? Math.round((resolved / total) * 100) : 0;

    const cards = [
      { label: t("adb_rep_total_filed"), value: total, cls: "border-primary text-dark" },
      { label: t("adb_rep_still_open"), value: openCount, cls: "border-warning text-warning" },
      { label: t("adb_rep_resolved"), value: resolved, cls: "border-success text-success" },
      { label: t("adb_rep_resolution_rate"), value: resolutionRate + "%", cls: "border-info text-info" },
    ];
    summaryEl.innerHTML = cards
      .map(
        (c) => `
      <div class="col-md-3 col-6">
        <div class="gvp-card p-3 border-start border-4 ${c.cls}">
          <div class="text-muted small">${escapeHtml(c.label)}</div>
          <div class="fs-2 fw-bold">${escapeHtml(c.value)}</div>
        </div>
      </div>`
      )
      .join("");
  }

  const tbody = document.getElementById("adminReportBuildingTbody");
  if (!tbody) return;
  const groups = groupComplaintsBy(list, (c) => c.department || c.building);
  const keys = Object.keys(groups).sort((a, b) => groups[b].total - groups[a].total);

  if (keys.length === 0) {
    tbody.innerHTML = `<tr><td colspan="6" class="text-center py-4 text-muted">${escapeHtml(t("msg_no_complaints"))}</td></tr>`;
    return;
  }

  tbody.innerHTML = keys
    .map((key) => {
      const g = groups[key];
      return `
        <tr>
          <td><strong>${escapeHtml(key)}</strong></td>
          <td>${g.total}</td>
          <td>${g.Pending}</td>
          <td>${g.ProgressGroup}</td>
          <td>${g.Resolved}</td>
          <td>${g.Rejected}</td>
        </tr>`;
    })
    .join("");
}

function filterAdminDashboardAndSwitchTab(categoryKey) {
  switchAdminTab("dashboard");
  const filterInput = document.getElementById("adminFilterInput");
  if (filterInput) filterInput.value = categoryKey;
  applyAdminFiltersAndRender();
}

function switchAdminTab(tabName) {
  ["dashboard", "categories", "reports", "departments", "users", "contacts"].forEach((name) => {
    const panel = document.getElementById("adminTab" + name.charAt(0).toUpperCase() + name.slice(1));
    if (panel) panel.style.display = name === tabName ? "" : "none";
  });
  document.querySelectorAll("[data-admin-tab]").forEach((link) => {
    link.classList.toggle("active", link.dataset.adminTab === tabName);
  });
  if (tabName === "users") loadAdminUsers();
  if (tabName === "contacts") loadAdminContacts();
  if (tabName === "departments") renderAdminDepartmentsTable();
}

function bindAdminSidebarTabs() {
  document.querySelectorAll("[data-admin-tab]").forEach((link) => {
    if (link.dataset.bound) return;
    link.dataset.bound = "true";
    link.addEventListener("click", (e) => {
      e.preventDefault();
      switchAdminTab(link.dataset.adminTab);
    });
  });
}

function setTextIfExists(id, value) {
  const el = document.getElementById(id);
  if (el) el.textContent = value;
}

function renderAdminComplaintsTable(list) {
  const tbody = document.getElementById("adminComplaintsTbody");
  if (!tbody) return;

  if (list.length === 0) {
    tbody.innerHTML = `<tr><td colspan="6" class="text-center py-4 text-muted">${escapeHtml(t("msg_no_complaints"))}</td></tr>`;
    return;
  }

  tbody.innerHTML = list
    .map((c) => {
      const isEmergency = Boolean(c.isEmergency) || (c.priority || "").toLowerCase() === "emergency";
      return `
    <tr class="${isEmergency ? "table-danger" : ""}">
      <td><strong>${escapeHtml(c.ticketId)}</strong></td>
      <td>
        <div class="fw-bold">
          ${escapeHtml(c.title)}
          ${isEmergency ? `<span class="badge bg-danger text-white fw-bold ms-2">EMERGENCY</span>` : ""}
        </div>
        <small class="text-muted">${escapeHtml(c.categoryName || c.category)} · ${isEmergency ? `<span class="text-danger fw-semibold">EMERGENCY</span>` : escapeHtml(getPriorityLabel(c.priority || "Normal"))}</small>
      </td>
      <td>
        <div>${escapeHtml(c.fullName)}</div>
        <small class="text-muted">${escapeHtml(c.email)} (${escapeHtml(c.campusRole || c.role || "")})</small>
      </td>
      <td>
        <div>${escapeHtml(c.building)}</div>
        ${c.department ? `<small class="text-muted">${escapeHtml(c.department)}</small>` : ""}
      </td>
      <td><span class="badge ${getStatusBadgeClass(c.status)}">${escapeHtml(getStatusLabel(c.status))}</span></td>
      <td class="text-nowrap">
        <button onclick="openAdminDetailModal('${escapeHtml(c.ticketId)}')" class="btn btn-sm btn-outline-primary me-1"><i class="bi bi-eye"></i> ${escapeHtml(t("btn_view"))}</button>
        <button onclick="openAdminActionModal('${escapeHtml(c.ticketId)}')" class="btn btn-sm btn-gvp-primary"><i class="bi bi-pencil-square"></i> ${escapeHtml(t("adb_col_action"))}</button>
      </td>
    </tr>`;
    })
    .join("");
}

function openAdminDetailModal(ticketId) {
  const c = adminComplaintsCache.find((item) => item.ticketId === ticketId);
  if (!c) return;
  const modalEl = document.getElementById("adminDetailModal");
  if (!modalEl) return;

  document.getElementById("detailModalTitle").textContent = `${c.ticketId} — ${c.title}`;
  document.getElementById("detailModalBody").innerHTML = renderComplaintTrackingCard(c);
  new bootstrap.Modal(modalEl).show();
}

function openAdminActionModal(ticketId) {
  const c = adminComplaintsCache.find((item) => item.ticketId === ticketId);
  if (!c) return;

  const modalEl = document.getElementById("adminActionModal");
  if (!modalEl) return;

  document.getElementById("modalComplaintId").value = c.ticketId;
  document.getElementById("modalComplaintTitle").textContent = `${c.ticketId} - ${c.title}`;
  document.getElementById("modalAssignee").value = c.assignedTo || "";
  document.getElementById("modalStatus").value = c.status;
  document.getElementById("modalNote").value = "";

  const deptSelect = document.getElementById("modalDepartmentCode");
  const otherWrap = document.getElementById("modalOtherDepartmentWrap");
  const otherInput = document.getElementById("modalOtherDepartmentInput");
  if (deptSelect) {
    deptSelect.value = c.departmentCode || "";
    const isOther = deptSelect.value === "OTHER";
    if (otherWrap) otherWrap.classList.toggle("d-none", !isOther);
    if (otherInput) otherInput.value = c.otherDepartmentDescription || "";
  }

  new bootstrap.Modal(modalEl).show();
}

async function saveAdminAction() {
  const ticketId = document.getElementById("modalComplaintId").value;
  const assignee = document.getElementById("modalAssignee").value.trim();
  const newStatus = document.getElementById("modalStatus").value;
  const departmentCode = document.getElementById("modalDepartmentCode")?.value || "";
  const otherDepartmentDescription = document.getElementById("modalOtherDepartmentInput")?.value.trim() || "";
  const note = document.getElementById("modalNote")?.value.trim() || "";

  try {
    await apiJson(`/api/complaints/${encodeURIComponent(ticketId)}/status`, "PUT", {
      status: newStatus,
      assignedTo: assignee,
      departmentCode: departmentCode || null,
      otherDepartmentDescription: departmentCode === "OTHER" ? otherDepartmentDescription : null,
      note: note || null,
    });
    const modalEl = document.getElementById("adminActionModal");
    if (modalEl) bootstrap.Modal.getInstance(modalEl)?.hide();
    showAlert(document.getElementById("adminGlobalAlert"), t("msg_status_updated"), "success");
    await renderAdminDashboard();
  } catch (err) {
    alert(err.message);
  }
}

/* ===================== Admin: Department Management ===================== */

function renderAdminDepartmentsTable() {
  const tbody = document.getElementById("adminDepartmentsTbody");
  if (!tbody) return;
  if (!adminDepartmentsCache || adminDepartmentsCache.length === 0) {
    tbody.innerHTML = `<tr><td colspan="5" class="text-center py-4 text-muted">${escapeHtml(t("table_no_data"))}</td></tr>`;
    return;
  }

  tbody.innerHTML = adminDepartmentsCache
    .map(
      (d) => `
      <tr>
        <td><code>${escapeHtml(d.code)}</code></td>
        <td>
          <div class="fw-semibold">${escapeHtml(getDeptLocalizedName(d))}</div>
          <small class="text-muted">${escapeHtml(d.nameEn)} / ${escapeHtml(d.nameGu)} / ${escapeHtml(d.nameHi)}</small>
        </td>
        <td>
          <div>${escapeHtml(d.adminName || "-")}</div>
          <small class="text-muted">${escapeHtml(d.adminEmail || "")}</small>
        </td>
        <td>
          <span class="badge ${d.active ? "bg-success" : "bg-secondary"}">${escapeHtml(d.active ? t("adb_dept_active") : t("adb_dept_inactive"))}</span>
        </td>
        <td>
          <button type="button" class="btn btn-sm btn-outline-primary" onclick="openDepartmentModal('${escapeHtml(d.code)}')">
            <i class="bi bi-pencil"></i> ${escapeHtml(t("btn_edit"))}
          </button>
        </td>
      </tr>`
    )
    .join("");
}

function openDepartmentModal(code = null) {
  const modalEl = document.getElementById("departmentModal");
  if (!modalEl) return;
  const alertBox = document.getElementById("departmentModalAlert");
  if (alertBox) alertBox.innerHTML = "";

  const adminSelect = document.getElementById("deptAdminSelect");
  if (adminSelect) {
    adminSelect.innerHTML = adminAdminsCache
      .map((a) => `<option value="${a.id}">${escapeHtml(a.fullName)} (${escapeHtml(a.email)})</option>`)
      .join("");
  }

  const editInput = document.getElementById("deptEditOriginalCode");
  const codeInput = document.getElementById("deptCodeInput");
  const existing = code ? adminDepartmentsCache.find((d) => d.code === code) : null;

  if (existing) {
    editInput.value = existing.code;
    codeInput.value = existing.code;
    codeInput.readOnly = true;
    document.getElementById("deptNameEnInput").value = existing.nameEn || "";
    document.getElementById("deptNameGuInput").value = existing.nameGu || "";
    document.getElementById("deptNameHiInput").value = existing.nameHi || "";
    document.getElementById("deptOrderInput").value = existing.displayOrder || 1;
    document.getElementById("deptActiveInput").checked = !!existing.active;
    if (adminSelect && existing.adminUserId) adminSelect.value = String(existing.adminUserId);
  } else {
    editInput.value = "";
    codeInput.value = "";
    codeInput.readOnly = false;
    document.getElementById("deptNameEnInput").value = "";
    document.getElementById("deptNameGuInput").value = "";
    document.getElementById("deptNameHiInput").value = "";
    document.getElementById("deptOrderInput").value = adminDepartmentsCache.length + 1;
    document.getElementById("deptActiveInput").checked = true;
  }

  new bootstrap.Modal(modalEl).show();
}

async function handleDepartmentSave(e) {
  e.preventDefault();
  const alertBox = document.getElementById("departmentModalAlert");
  const editCode = document.getElementById("deptEditOriginalCode").value;
  const payload = {
    code: document.getElementById("deptCodeInput").value.trim(),
    nameEn: document.getElementById("deptNameEnInput").value.trim(),
    nameGu: document.getElementById("deptNameGuInput").value.trim(),
    nameHi: document.getElementById("deptNameHiInput").value.trim(),
    displayOrder: parseInt(document.getElementById("deptOrderInput").value, 10) || 1,
    active: document.getElementById("deptActiveInput").checked,
    adminUserId: parseInt(document.getElementById("deptAdminSelect").value, 10),
  };

  try {
    if (editCode) {
      await apiJson(`/api/departments/${encodeURIComponent(editCode)}`, "PUT", payload);
    } else {
      await apiJson("/api/departments", "POST", payload);
    }
    const modalEl = document.getElementById("departmentModal");
    if (modalEl) bootstrap.Modal.getInstance(modalEl)?.hide();
    showAlert(document.getElementById("adminDeptAlert"), t("msg_dept_saved"), "success");
    await renderAdminDashboard();
  } catch (err) {
    showAlert(alertBox, err.message);
  }
}

/* ===================== Admin: Registered Users & Contacts ===================== */

async function loadAdminUsers() {
  const tbody = document.getElementById("adminUsersTbody");
  if (!tbody) return;
  tbody.innerHTML = `<tr><td colspan="7" class="text-center py-4 text-muted">${escapeHtml(t("loading_text"))}</td></tr>`;
  try {
    adminUsersCache = await apiRequest("/api/admin/users");
    renderAdminUsersTable();
  } catch (err) {
    tbody.innerHTML = `<tr><td colspan="7" class="text-center py-4 text-danger">${escapeHtml(err.message)}</td></tr>`;
  }
}

function renderAdminUsersTable() {
  const tbody = document.getElementById("adminUsersTbody");
  if (!tbody) return;
  if (!adminUsersCache || adminUsersCache.length === 0) {
    tbody.innerHTML = `<tr><td colspan="7" class="text-center py-4 text-muted">${escapeHtml(t("table_no_data"))}</td></tr>`;
    return;
  }

  tbody.innerHTML = adminUsersCache
    .map(
      (u) => `
      <tr>
        <td><strong>${escapeHtml(u.fullName)}</strong></td>
        <td>${escapeHtml(u.email)}</td>
        <td>${escapeHtml(u.mobile)}</td>
        <td>
          <span>${escapeHtml(u.campusRole || "-")}</span>
          <span class="badge ${u.role === "ADMIN" ? "bg-danger" : "bg-secondary"} ms-1">${escapeHtml(u.role)}</span>
        </td>
        <td>${u.complaintCount || 0}</td>
        <td>
          <span class="badge ${u.enabled ? "bg-success" : "bg-danger"}">${escapeHtml(u.enabled ? t("adb_dept_active") : t("adb_user_disabled"))}</span>
        </td>
        <td class="text-nowrap">
          <button type="button" class="btn btn-sm btn-outline-secondary me-1" onclick="toggleUserEnabled(${u.id}, ${!u.enabled})">
            ${escapeHtml(u.enabled ? t("adb_btn_disable") : t("adb_btn_enable"))}
          </button>
          <button type="button" class="btn btn-sm btn-outline-primary" onclick="toggleUserRole(${u.id}, '${u.role === "ADMIN" ? "USER" : "ADMIN"}')">
            ${escapeHtml(u.role === "ADMIN" ? t("adb_btn_make_user") : t("adb_btn_make_admin"))}
          </button>
        </td>
      </tr>`
    )
    .join("");
}

async function toggleUserEnabled(id, enabled) {
  try {
    const res = await apiJson(`/api/admin/users/${id}/enabled`, "PUT", { enabled });
    showAlert(document.getElementById("adminUsersAlert"), res.message, "success");
    await loadAdminUsers();
  } catch (err) {
    showAlert(document.getElementById("adminUsersAlert"), err.message);
  }
}

async function toggleUserRole(id, role) {
  try {
    const res = await apiJson(`/api/admin/users/${id}/role`, "PUT", { role });
    showAlert(document.getElementById("adminUsersAlert"), res.message, "success");
    await loadAdminUsers();
    adminAdminsCache = await apiRequest("/api/admin/admins");
  } catch (err) {
    showAlert(document.getElementById("adminUsersAlert"), err.message);
  }
}

async function loadAdminContacts() {
  const tbody = document.getElementById("adminContactsTbody");
  if (!tbody) return;
  tbody.innerHTML = `<tr><td colspan="5" class="text-center py-4 text-muted">${escapeHtml(t("loading_text"))}</td></tr>`;
  try {
    adminContactsCache = await apiRequest("/api/admin/contacts");
    renderAdminContactsTable();
  } catch (err) {
    tbody.innerHTML = `<tr><td colspan="5" class="text-center py-4 text-danger">${escapeHtml(err.message)}</td></tr>`;
  }
}

function renderAdminContactsTable() {
  const tbody = document.getElementById("adminContactsTbody");
  if (!tbody) return;
  if (!adminContactsCache || adminContactsCache.length === 0) {
    tbody.innerHTML = `<tr><td colspan="5" class="text-center py-4 text-muted">${escapeHtml(t("table_no_data"))}</td></tr>`;
    return;
  }
  tbody.innerHTML = adminContactsCache
    .map(
      (c) => `
      <tr>
        <td>${escapeHtml(c.fullName)}</td>
        <td>${escapeHtml(c.email)}${c.phone ? `<br/><small class="text-muted">${escapeHtml(c.phone)}</small>` : ""}</td>
        <td><strong>${escapeHtml(c.subject)}</strong></td>
        <td>${escapeHtml(c.message)}</td>
        <td><small class="text-muted">${escapeHtml(formatDateTime(c.createdAt))}</small></td>
      </tr>`
    )
    .join("");
}

/* ===================== Profile ===================== */

async function loadProfile() {
  const user = await getCurrentUser();
  if (!user) {
    window.location.href = "/login.html";
    return;
  }

  const dashLink = document.getElementById("profileDashboardLink");
  if (dashLink && user.role === "ADMIN") {
    dashLink.href = "/admin-dashboard.html";
  }

  const nameHeading = document.getElementById("profileFullNameHeading");
  if (nameHeading) nameHeading.textContent = user.fullName;

  const initials = (user.fullName || "U")
    .split(" ")
    .map((p) => p[0])
    .slice(0, 2)
    .join("")
    .toUpperCase();
  const avatar = document.getElementById("profileAvatarInitials");
  if (avatar) avatar.textContent = initials;

  const roleLine = document.getElementById("profileRoleLine");
  if (roleLine) {
    roleLine.textContent = user.role === "ADMIN" ? t("role_admin") : user.department || user.campusRole || t("role_other");
  }

  const form = document.getElementById("profileForm");
  if (form) {
    form.fullName.value = user.fullName || "";
    form.email.value = user.email || "";
    form.mobile.value = user.mobile || "";
    form.role.value = user.campusRole || user.role || "";
    if (form.address) form.address.value = user.address || "";
  }
}

async function handleProfileUpdate(e) {
  e.preventDefault();
  const form = e.target;
  const alertBox = document.getElementById("profileAlert");

  try {
    await apiJson("/api/users/me", "PUT", {
      fullName: form.fullName.value.trim(),
      mobile: form.mobile.value.trim(),
      address: form.address ? form.address.value.trim() : "",
    });
    showAlert(alertBox, t("msg_profile_updated"), "success");
    await loadProfile();
  } catch (err) {
    showAlert(alertBox, err.message);
  }
}

async function handleChangePassword(e) {
  e.preventDefault();
  const form = e.target;
  const alertBox = document.getElementById("profileAlert");

  if (form.newPassword.value !== form.confirmPassword.value) {
    showAlert(alertBox, t("msg_password_mismatch"));
    return;
  }

  try {
    const data = await apiJson("/api/users/me/change-password", "POST", {
      currentPassword: form.currentPassword.value,
      newPassword: form.newPassword.value,
    });
    showAlert(alertBox, data.message || t("msg_password_updated"), "success");
    form.reset();
  } catch (err) {
    showAlert(alertBox, err.message);
  }
}

/* ===================== Helper Badge Classes ===================== */

function getStatusBadgeClass(status) {
  switch (status) {
    case "Pending":
      return "badge-pending";
    case "Assigned":
      return "badge-assigned";
    case "In Progress":
    case "In_Progress":
      return "badge-progress";
    case "Resolved":
      return "badge-resolved";
    case "Rejected":
      return "badge-rejected";
    default:
      return "bg-secondary";
  }
}

function getPriorityBadgeClass(priority) {
  switch (priority) {
    case "Low":
      return "badge-priority-low";
    case "Medium":
      return "badge-priority-medium";
    case "High":
      return "badge-priority-high";
    case "Emergency":
      return "badge-priority-emergency";
    case "Normal":
      return "bg-secondary-subtle text-dark border";
    default:
      return "bg-secondary";
  }
}
