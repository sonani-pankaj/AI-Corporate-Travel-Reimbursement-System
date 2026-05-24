(function () {
  const ACCESS_TOKEN_KEY = "travel_access_token";
  const REFRESH_TOKEN_KEY = "travel_refresh_token";
  const SESSION_KEY = "travel_user_session";

  function getToken() {
    return localStorage.getItem(ACCESS_TOKEN_KEY);
  }

  function setTokens(accessToken, refreshToken) {
    localStorage.setItem(ACCESS_TOKEN_KEY, accessToken);
    localStorage.setItem(REFRESH_TOKEN_KEY, refreshToken);
  }

  function getRefreshToken() {
    return localStorage.getItem(REFRESH_TOKEN_KEY);
  }

  function clearAuthState() {
    localStorage.removeItem(ACCESS_TOKEN_KEY);
    localStorage.removeItem(REFRESH_TOKEN_KEY);
    localStorage.removeItem(SESSION_KEY);
  }

  function setSession(authResponse) {
    const roles = Array.isArray(authResponse.roles) ? authResponse.roles : [];
    const session = {
      email: authResponse.email || "",
      roles: roles
    };
    localStorage.setItem(SESSION_KEY, JSON.stringify(session));
  }

  function getSession() {
    try {
      const raw = localStorage.getItem(SESSION_KEY);
      return raw ? JSON.parse(raw) : null;
    } catch (error) {
      return null;
    }
  }

  function hasRole(session, roleName) {
    if (!session || !Array.isArray(session.roles)) {
      return false;
    }
    return session.roles.includes(roleName);
  }

  function resolveHomePath(session) {
    if (hasRole(session, "SYSTEM_ADMIN")) {
      return "/manager/review";
    }
    if (hasRole(session, "EMPLOYEE")) {
      return "/employee/dashboard";
    }
    if (hasRole(session, "MANAGER")) {
      return "/manager/review";
    }
    if (hasRole(session, "FINANCE_ADMIN")) {
      return "/finance/dashboard";
    }
    return "/login";
  }

  function applyWelcomeAndNavigation() {
    const session = getSession();
    const welcomeUser = document.getElementById("welcomeUser");
    if (welcomeUser) {
      welcomeUser.textContent = session && session.email ? session.email : "Guest";
    }

    const isAdmin = hasRole(session, "SYSTEM_ADMIN");
    const isEmployee = hasRole(session, "EMPLOYEE");
    const isManager = hasRole(session, "MANAGER");
    const isFinance = hasRole(session, "FINANCE_ADMIN");
    const showEmployee = isEmployee && !isAdmin;

    const navEmployee = document.getElementById("navEmployee");
    const navSubmit = document.getElementById("navSubmit");
    const navManager = document.getElementById("navManager");
    const navFinance = document.getElementById("navFinance");
    const navAi = document.getElementById("navAi");
    const navLogout = document.getElementById("navLogout");

    if (navEmployee) {
      navEmployee.style.display = showEmployee ? "" : "none";
    }
    if (navSubmit) {
      navSubmit.style.display = showEmployee ? "" : "none";
    }

    if (navManager) {
      navManager.style.display = (isManager || isAdmin) ? "" : "none";
    }
    if (navFinance) {
      navFinance.style.display = (isFinance || isAdmin) ? "" : "none";
    }
    if (navAi) {
      navAi.style.display = isAdmin ? "" : "none";
    }
    if (navLogout) {
      navLogout.style.display = session ? "" : "none";
    }
  }

  function guardCurrentPageByRole() {
    const requiredRoles = document.body ? document.body.getAttribute("data-required-roles") : null;
    if (!requiredRoles) {
      return;
    }

    const session = getSession();
    if (!session) {
      window.location.href = "/login";
      return;
    }

    const accepted = requiredRoles.split(",").map(function (role) {
      return role.trim();
    });

    const authorized = accepted.some(function (role) {
      return hasRole(session, role);
    });

    if (!authorized) {
      window.location.href = resolveHomePath(session);
    }
  }

  function jsonHeaders() {
    const headers = { "Content-Type": "application/json" };
    const token = getToken();
    if (token) {
      headers.Authorization = "Bearer " + token;
    }
    return headers;
  }

  async function postJson(url, payload) {
    const response = await fetch(url, {
      method: "POST",
      headers: jsonHeaders(),
      body: JSON.stringify(payload)
    });

    const contentType = response.headers.get("content-type") || "";
    const body = contentType.includes("application/json") ? await response.json() : await response.text();

    if (!response.ok) {
      const message = typeof body === "string" ? body : (body.error || "Request failed");
      throw new Error(message);
    }

    return body;
  }

  async function sendJson(method, url, payload) {
    const options = {
      method: method,
      headers: jsonHeaders()
    };

    if (payload !== undefined) {
      options.body = JSON.stringify(payload);
    }

    const response = await fetch(url, options);
    const contentType = response.headers.get("content-type") || "";
    const body = contentType.includes("application/json") ? await response.json() : await response.text();

    if (!response.ok) {
      const message = typeof body === "string" ? body : (body.error || "Request failed");
      throw new Error(message);
    }

    return body;
  }

  async function getJson(url) {
    const response = await fetch(url, {
      method: "GET",
      headers: jsonHeaders()
    });

    const contentType = response.headers.get("content-type") || "";
    const body = contentType.includes("application/json") ? await response.json() : await response.text();

    if (!response.ok) {
      const message = typeof body === "string" ? body : (body.error || "Request failed");
      throw new Error(message);
    }

    return body;
  }

  function showMessage(id, message, type) {
    const el = document.getElementById(id);
    if (!el) {
      return;
    }
    el.classList.remove("d-none", "alert-success", "alert-danger", "alert-info");
    el.classList.add("alert-" + type);
    el.textContent = message;
  }

  function ensureReceiptPreviewModal() {
    let overlay = document.getElementById("receiptPreviewOverlay");
    if (overlay) {
      return overlay;
    }

    overlay = document.createElement("div");
    overlay.id = "receiptPreviewOverlay";
    overlay.className = "d-none position-fixed top-0 start-0 w-100 h-100";
    overlay.style.background = "rgba(0,0,0,0.7)";
    overlay.style.zIndex = "1080";
    overlay.innerHTML =
      "<div class='position-absolute top-50 start-50 translate-middle bg-white rounded shadow p-3' style='width:min(92vw,980px); max-height:88vh; overflow:auto;'>" +
        "<div class='d-flex justify-content-between align-items-center mb-2'>" +
          "<h2 class='h6 mb-0'>Uploaded Receipts</h2>" +
          "<button type='button' class='btn btn-sm btn-outline-secondary' id='closeReceiptPreviewBtn'>Close</button>" +
        "</div>" +
        "<div id='receiptPreviewContent' class='d-grid gap-3'></div>" +
      "</div>";

    document.body.appendChild(overlay);

    const closeButton = document.getElementById("closeReceiptPreviewBtn");
    closeButton.addEventListener("click", function () {
      const content = document.getElementById("receiptPreviewContent");
      if (content) {
        content.querySelectorAll("[data-object-url]").forEach(function (el) {
          URL.revokeObjectURL(el.getAttribute("data-object-url"));
        });
        content.innerHTML = "";
      }
      overlay.classList.add("d-none");
    });

    return overlay;
  }

  let tesseractLoaderPromise = null;

  function ensureTesseractLoaded() {
    if (window.Tesseract) {
      return Promise.resolve(window.Tesseract);
    }

    if (tesseractLoaderPromise) {
      return tesseractLoaderPromise;
    }

    tesseractLoaderPromise = new Promise(function (resolve, reject) {
      const script = document.createElement("script");
      script.src = "https://cdn.jsdelivr.net/npm/tesseract.js@5/dist/tesseract.min.js";
      script.async = true;
      script.onload = function () {
        if (window.Tesseract) {
          resolve(window.Tesseract);
          return;
        }
        reject(new Error("OCR engine loaded but unavailable"));
      };
      script.onerror = function () {
        reject(new Error("Unable to load OCR engine"));
      };
      document.head.appendChild(script);
    });

    return tesseractLoaderPromise;
  }

  async function extractOcrTextFromImage(objectUrl, onProgress) {
    const Tesseract = await ensureTesseractLoaded();
    const result = await Tesseract.recognize(objectUrl, "eng", {
      logger: function (message) {
        if (onProgress) {
          onProgress(message);
        }
      }
    });

    const text = result && result.data && typeof result.data.text === "string"
      ? result.data.text.trim()
      : "";
    return text;
  }

  async function copyToClipboard(text) {
    if (!text) {
      throw new Error("No OCR text available to copy");
    }

    if (navigator.clipboard && navigator.clipboard.writeText) {
      await navigator.clipboard.writeText(text);
      return;
    }

    const helper = document.createElement("textarea");
    helper.value = text;
    helper.style.position = "fixed";
    helper.style.left = "-9999px";
    document.body.appendChild(helper);
    helper.focus();
    helper.select();
    const copied = document.execCommand("copy");
    helper.remove();

    if (!copied) {
      throw new Error("Copy to clipboard is unavailable in this browser");
    }
  }

  function bindReceiptOcrActions(container) {
    if (!container) {
      return;
    }

    const ocrButtons = container.querySelectorAll("[data-action='run-ocr']");
    ocrButtons.forEach(function (button) {
      button.addEventListener("click", async function () {
        const wrapper = button.closest("[data-receipt-card]");
        if (!wrapper) {
          return;
        }

        const output = wrapper.querySelector("[data-ocr-output]");
        const status = wrapper.querySelector("[data-ocr-status]");
        const copyButton = wrapper.querySelector("[data-action='copy-ocr']");
        const objectUrl = button.getAttribute("data-object-url");
        if (!output || !status || !copyButton || !objectUrl) {
          return;
        }

        button.disabled = true;
        copyButton.disabled = true;
        status.className = "text-muted small mt-2";
        status.textContent = "Starting OCR...";

        try {
          const text = await extractOcrTextFromImage(objectUrl, function (message) {
            if (message && message.status === "recognizing text" && typeof message.progress === "number") {
              const percent = Math.round(message.progress * 100);
              status.textContent = "Running OCR... " + percent + "%";
            }
          });

          output.classList.remove("d-none");
          output.textContent = text || "No text detected from this receipt image.";
          output.setAttribute("data-ocr-text", text || "");
          copyButton.disabled = !text;
          status.className = "text-success small mt-2";
          status.textContent = text
            ? "OCR complete. You can now copy the extracted text."
            : "OCR complete, but no text was detected.";
        } catch (error) {
          output.classList.remove("d-none");
          output.textContent = "";
          output.setAttribute("data-ocr-text", "");
          status.className = "text-danger small mt-2";
          status.textContent = "OCR failed: " + (error && error.message ? error.message : "Unknown error");
        } finally {
          button.disabled = false;
        }
      });
    });

    const copyButtons = container.querySelectorAll("[data-action='copy-ocr']");
    copyButtons.forEach(function (button) {
      button.addEventListener("click", async function () {
        const wrapper = button.closest("[data-receipt-card]");
        if (!wrapper) {
          return;
        }

        const output = wrapper.querySelector("[data-ocr-output]");
        const status = wrapper.querySelector("[data-ocr-status]");
        if (!output || !status) {
          return;
        }

        const text = output.getAttribute("data-ocr-text") || "";

        try {
          await copyToClipboard(text);
          status.className = "text-success small mt-2";
          status.textContent = "OCR text copied to clipboard.";
        } catch (error) {
          status.className = "text-danger small mt-2";
          status.textContent = "Copy failed: " + (error && error.message ? error.message : "Unknown error");
        }
      });
    });
  }

  async function openReceiptPreviewModal(reimbursementId, receipts) {
    if (!Array.isArray(receipts) || receipts.length === 0) {
      window.alert("No uploaded receipts for reimbursement #" + reimbursementId);
      return;
    }

    const overlay = ensureReceiptPreviewModal();
    const content = document.getElementById("receiptPreviewContent");
    content.innerHTML = "<div class='text-muted small'>Loading receipt previews...</div>";
    overlay.classList.remove("d-none");

    const token = getToken();
    const previews = [];

    for (const receipt of receipts) {
      try {
        const response = await fetch("/api/reimbursements/" + reimbursementId + "/receipts/" + receipt.id + "/content", {
          method: "GET",
          headers: token ? { Authorization: "Bearer " + token } : {}
        });

        if (!response.ok) {
          throw new Error("Unable to load " + (receipt.originalFilename || ("receipt #" + receipt.id)));
        }

        const blob = await response.blob();
        const objectUrl = URL.createObjectURL(blob);
        const type = (blob.type || "").toLowerCase();

        let bodyHtml = "<div class='text-muted small'>Unsupported format for inline preview.</div>";
        if (type.startsWith("image/")) {
          bodyHtml =
            "<img src='" + objectUrl + "' data-object-url='" + objectUrl + "' alt='receipt image' style='max-width:100%; height:auto;' class='rounded border'>" +
            "<div class='mt-2 d-flex flex-wrap gap-2'>" +
              "<button type='button' class='btn btn-sm btn-outline-primary' data-action='run-ocr' data-object-url='" + objectUrl + "'>Extract OCR Text</button>" +
              "<button type='button' class='btn btn-sm btn-outline-secondary' data-action='copy-ocr' disabled>Copy OCR Text</button>" +
            "</div>" +
            "<pre class='bg-light border rounded p-2 mt-2 mb-0 small d-none' data-ocr-output data-ocr-text=''></pre>" +
            "<div class='text-muted small mt-2' data-ocr-status>Click Extract OCR Text to read this receipt image.</div>";
        } else if (type === "application/pdf") {
          bodyHtml = "<iframe src='" + objectUrl + "' data-object-url='" + objectUrl + "' title='receipt pdf' style='width:100%; height:520px;' class='border rounded'></iframe>";
        }

        previews.push(
          "<div class='border rounded p-2' data-receipt-card>" +
            "<div class='small fw-semibold mb-2'>" + (receipt.originalFilename || ("Receipt #" + receipt.id)) +
            (receipt.receiptDate ? (" | Date: " + receipt.receiptDate) : "") +
            "</div>" +
            bodyHtml +
          "</div>"
        );
      } catch (error) {
        previews.push(
          "<div class='border rounded p-2'>" +
            "<div class='small fw-semibold'>" + (receipt.originalFilename || ("Receipt #" + receipt.id)) + "</div>" +
            "<div class='text-danger small'>" + error.message + "</div>" +
          "</div>"
        );
      }
    }

    content.innerHTML = previews.join("");
    bindReceiptOcrActions(content);
  }

  function bindLogin() {
    const form = document.getElementById("loginForm");
    if (!form) {
      return;
    }

    form.addEventListener("submit", async function (event) {
      event.preventDefault();
      try {
        const result = await postJson("/api/auth/login", {
          email: document.getElementById("email").value,
          password: document.getElementById("password").value
        });
        setTokens(result.accessToken, result.refreshToken);
        setSession(result);
        showMessage("loginMessage", "Login successful. Redirecting...", "success");
        setTimeout(function () {
          window.location.href = resolveHomePath({ roles: result.roles || [], email: result.email || "" });
        }, 500);
      } catch (error) {
        showMessage("loginMessage", error.message, "danger");
      }
    });
  }

  function bindRegister() {
    const form = document.getElementById("registerForm");
    if (!form) {
      return;
    }

    form.addEventListener("submit", async function (event) {
      event.preventDefault();
      try {
        const result = await postJson("/api/auth/register", {
          firstName: document.getElementById("firstName").value,
          lastName: document.getElementById("lastName").value,
          department: document.getElementById("department").value,
          email: document.getElementById("email").value,
          password: document.getElementById("password").value
        });
        setTokens(result.accessToken, result.refreshToken);
        setSession(result);
        showMessage("registerMessage", "Registration successful. Redirecting...", "success");
        setTimeout(function () {
          window.location.href = "/employee/dashboard";
        }, 500);
      } catch (error) {
        showMessage("registerMessage", error.message, "danger");
      }
    });
  }

  function bindLogout() {
    const logoutLink = document.getElementById("navLogout");
    if (!logoutLink) {
      return;
    }

    logoutLink.addEventListener("click", async function (event) {
      event.preventDefault();
      const refreshToken = getRefreshToken();
      try {
        if (refreshToken) {
          await postJson("/api/auth/logout", {
            refreshToken: refreshToken
          });
        }
      } catch (error) {
        // Logout should still succeed client-side even if API logout fails.
      } finally {
        clearAuthState();
        window.location.href = "/login";
      }
    });
  }

  function bindDailyExpenseRows() {
    const addButton = document.getElementById("addExpenseDayBtn");
    const tableBody = document.getElementById("dailyExpenseTableBody");
    const totalAmountInput = document.getElementById("totalAmount");
    const tripStartDateInput = document.getElementById("tripStartDate");
    const tripEndDateInput = document.getElementById("tripEndDate");

    if (!addButton || !tableBody || !totalAmountInput) {
      return;
    }

    function recalculateTotal() {
      const amountInputs = tableBody.querySelectorAll(".expense-amount");
      let total = 0;
      amountInputs.forEach(function (input) {
        const value = Number(input.value || 0);
        if (!Number.isNaN(value)) {
          total += value;
        }
      });
      totalAmountInput.value = total > 0 ? total.toFixed(2) : "";
    }

    function getTripRange() {
      const start = tripStartDateInput && tripStartDateInput.value ? tripStartDateInput.value : "";
      const end = tripEndDateInput && tripEndDateInput.value ? tripEndDateInput.value : "";
      if (!start || !end || end < start) {
        return null;
      }
      return { start: start, end: end };
    }

    function applyExpenseDateConstraints(dateInput, defaultDate) {
      const range = getTripRange();
      if (!range) {
        dateInput.removeAttribute("min");
        dateInput.removeAttribute("max");
        if (defaultDate) {
          dateInput.value = defaultDate;
        }
        return;
      }

      dateInput.min = range.start;
      dateInput.max = range.end;

      if (defaultDate && defaultDate >= range.start && defaultDate <= range.end) {
        dateInput.value = defaultDate;
        return;
      }

      if (!dateInput.value || dateInput.value < range.start || dateInput.value > range.end) {
        dateInput.value = range.start;
      }
    }

    function syncExpenseDateConstraints() {
      const range = getTripRange();
      if (tripEndDateInput && tripStartDateInput && tripStartDateInput.value) {
        tripEndDateInput.min = tripStartDateInput.value;
      }
      if (tripEndDateInput && tripStartDateInput && tripEndDateInput.value && tripStartDateInput.value && tripEndDateInput.value < tripStartDateInput.value) {
        tripEndDateInput.value = tripStartDateInput.value;
      }

      const dateInputs = tableBody.querySelectorAll(".expense-date");
      dateInputs.forEach(function (dateInput) {
        if (!range) {
          dateInput.removeAttribute("min");
          dateInput.removeAttribute("max");
          return;
        }

        dateInput.min = range.start;
        dateInput.max = range.end;
        if (!dateInput.value || dateInput.value < range.start || dateInput.value > range.end) {
          dateInput.value = range.start;
        }
      });
    }

    function addRow(defaultDate) {
      const row = document.createElement("tr");
      row.innerHTML =
        "<td><input class='form-control expense-date' type='date' required></td>" +
        "<td><input class='form-control expense-category' maxlength='80' placeholder='Hotel/Meal/Taxi' required></td>" +
        "<td><input class='form-control expense-amount' type='number' step='0.01' min='0.01' required></td>" +
        "<td><input class='form-control expense-notes' maxlength='500' placeholder='Optional note'></td>" +
        "<td><input class='form-control expense-receipt-files' type='file' accept='.pdf,image/png,image/jpeg' multiple></td>" +
        "<td><button class='btn btn-outline-danger btn-sm remove-expense-row' type='button'>Remove</button></td>";

      tableBody.appendChild(row);

      const dateInput = row.querySelector(".expense-date");
      applyExpenseDateConstraints(dateInput, defaultDate);

      const amountInput = row.querySelector(".expense-amount");
      amountInput.addEventListener("input", recalculateTotal);

      const removeButton = row.querySelector(".remove-expense-row");
      removeButton.addEventListener("click", function () {
        row.remove();
        recalculateTotal();
      });
    }

    addButton.addEventListener("click", function () {
      addRow("");
    });

    if (tripStartDateInput) {
      tripStartDateInput.addEventListener("change", syncExpenseDateConstraints);
      tripStartDateInput.addEventListener("input", syncExpenseDateConstraints);
    }
    if (tripEndDateInput) {
      tripEndDateInput.addEventListener("change", syncExpenseDateConstraints);
      tripEndDateInput.addEventListener("input", syncExpenseDateConstraints);
    }

    addRow("");
    syncExpenseDateConstraints();
  }

  function bindSubmitReimbursement() {
    const form = document.getElementById("submitReimbursementForm");
    if (!form) {
      return;
    }

    async function uploadDailyReceipts(reimbursementId, rows) {
      const token = getToken();
      let uploadedCount = 0;

      for (const row of rows) {
        const filesInput = row.querySelector(".expense-receipt-files");
        const expenseDate = row.querySelector(".expense-date").value;
        const files = filesInput && filesInput.files ? Array.from(filesInput.files) : [];

        if (!expenseDate || files.length === 0) {
          continue;
        }

        const formData = new FormData();
        formData.append("receiptDate", expenseDate);
        files.forEach(function (file) {
          formData.append("files", file);
        });

        const response = await fetch("/api/reimbursements/" + reimbursementId + "/receipts", {
          method: "POST",
          headers: token ? { Authorization: "Bearer " + token } : {},
          body: formData
        });

        const contentType = response.headers.get("content-type") || "";
        const body = contentType.includes("application/json") ? await response.json() : await response.text();

        if (!response.ok) {
          const message = typeof body === "string" ? body : (body.error || "Receipt upload failed");
          throw new Error(message);
        }

        uploadedCount += Number(body.uploadedCount || files.length);
      }

      return uploadedCount;
    }

    form.addEventListener("submit", async function (event) {
      event.preventDefault();
      try {
        const tripStartDate = document.getElementById("tripStartDate").value;
        const tripEndDate = document.getElementById("tripEndDate").value;

        if (!tripStartDate || !tripEndDate || tripEndDate < tripStartDate) {
          throw new Error("Trip end date must be on or after trip start date.");
        }

        const rows = Array.from(document.querySelectorAll("#dailyExpenseTableBody tr"));

        for (const row of rows) {
          const expenseDate = row.querySelector(".expense-date").value;
          if (!expenseDate || expenseDate < tripStartDate || expenseDate > tripEndDate) {
            throw new Error("Each day-wise expense date must be between trip start and end dates.");
          }
        }

        const dailyExpenses = rows.map(function (row) {
          const filesInput = row.querySelector(".expense-receipt-files");
          const receiptReference = filesInput && filesInput.files && filesInput.files.length > 0
            ? Array.from(filesInput.files).map(function (file) { return file.name; }).join(", ")
            : "";

          return {
            expenseDate: row.querySelector(".expense-date").value,
            category: row.querySelector(".expense-category").value,
            amount: Number(row.querySelector(".expense-amount").value),
            notes: row.querySelector(".expense-notes").value,
            receiptReference: receiptReference
          };
        });

        const result = await postJson("/api/reimbursements", {
          title: document.getElementById("title").value,
          purpose: document.getElementById("purpose").value,
          tripStartDate: tripStartDate,
          tripEndDate: tripEndDate,
          currency: document.getElementById("currency").value,
          totalAmount: Number(document.getElementById("totalAmount").value),
          dailyExpenses: dailyExpenses
        });

        const uploadedCount = await uploadDailyReceipts(result.id, rows);
        const uploadMessage = uploadedCount > 0
          ? " and uploaded " + uploadedCount + " receipt(s)"
          : "";
        showMessage("submitMessage", "Submitted reimbursement ID " + result.id + uploadMessage, "success");

        form.reset();
        const tableBody = document.getElementById("dailyExpenseTableBody");
        tableBody.innerHTML = "";
        document.getElementById("addExpenseDayBtn").click();
      } catch (error) {
        showMessage("submitMessage", error.message, "danger");
      }
    });
  }

  function bindEmployeeDashboard() {
    const tableBody = document.getElementById("employeeReimbursementsTable");
    if (!tableBody) {
      return;
    }

    const statTotal = document.getElementById("statTotal");
    const statPending = document.getElementById("statPending");
    const statManagerApproved = document.getElementById("statManagerApproved");
    const statFinanceApproved = document.getElementById("statFinanceApproved");
    const statRejected = document.getElementById("statRejected");
    const progressBar = document.getElementById("employeeProgressBar");
    const progressLabel = document.getElementById("employeeProgressLabel");
    const progressHint = document.getElementById("employeeProgressHint");

    function showReceiptPopup(item) {
      const receipts = Array.isArray(item.receipts) ? item.receipts : [];
      if (receipts.length === 0) {
        window.alert("No uploaded receipts for reimbursement #" + item.id);
        return;
      }

      const lines = receipts.map(function (receipt, index) {
        return (index + 1) + ". " + (receipt.originalFilename || "file") +
          (receipt.receiptDate ? " | Date: " + receipt.receiptDate : "");
      });

      window.alert("Uploaded receipts for reimbursement #" + item.id + "\n\n" + lines.join("\n"));
    }

    function isEmployeeActionableStatus(status) {
      return status === "SUBMITTED" || status === "MANAGER_REJECTED" || status === "FINANCE_REJECTED";
    }

    function promptForUpdate(item) {
      const title = window.prompt("Edit title", item.title || "");
      if (title === null) {
        return null;
      }

      const purpose = window.prompt("Edit purpose", item.purpose || "");
      if (purpose === null) {
        return null;
      }

      const tripStartDate = window.prompt("Trip start date (YYYY-MM-DD)", item.tripStartDate || "");
      if (tripStartDate === null) {
        return null;
      }

      const tripEndDate = window.prompt("Trip end date (YYYY-MM-DD)", item.tripEndDate || "");
      if (tripEndDate === null) {
        return null;
      }

      const currency = window.prompt("Currency (3 letters)", item.currency || "USD");
      if (currency === null) {
        return null;
      }

      const totalAmount = window.prompt("Total amount", String(item.totalAmount || ""));
      if (totalAmount === null) {
        return null;
      }

      return {
        title: title,
        purpose: purpose,
        tripStartDate: tripStartDate,
        tripEndDate: tripEndDate,
        currency: currency,
        totalAmount: Number(totalAmount),
        dailyExpenses: []
      };
    }

    function statusLabel(status) {
      switch (status) {
        case "SUBMITTED":
          return "Submitted";
        case "MANAGER_APPROVED":
          return "Manager Approved";
        case "MANAGER_REJECTED":
          return "Manager Rejected";
        case "FINANCE_VALIDATED":
          return "Finance Validated";
        case "FINANCE_REJECTED":
          return "Finance Rejected";
        case "PAID":
          return "Paid";
        default:
          return status || "Unknown";
      }
    }

    function formatAmount(reimbursement) {
      const amount = Number(reimbursement.totalAmount || 0);
      const currency = reimbursement.currency || "USD";
      if (!Number.isFinite(amount)) {
        return currency + " 0.00";
      }
      return currency + " " + amount.toFixed(2);
    }

    function calculateProgress(reimbursements) {
      if (!Array.isArray(reimbursements) || reimbursements.length === 0) {
        return 0;
      }

      const weights = {
        SUBMITTED: 33,
        MANAGER_APPROVED: 66,
        FINANCE_VALIDATED: 100,
        PAID: 100,
        MANAGER_REJECTED: 0,
        FINANCE_REJECTED: 0
      };

      const sum = reimbursements.reduce(function (acc, item) {
        const weight = Object.prototype.hasOwnProperty.call(weights, item.status) ? weights[item.status] : 0;
        return acc + weight;
      }, 0);

      return Math.round(sum / reimbursements.length);
    }

    function renderStats(reimbursements) {
      const total = reimbursements.length;
      const pending = reimbursements.filter(function (item) {
        return item.status === "SUBMITTED" || item.status === "MANAGER_APPROVED";
      }).length;
      const managerApproved = reimbursements.filter(function (item) {
        return item.status === "MANAGER_APPROVED";
      }).length;
      const financeApproved = reimbursements.filter(function (item) {
        return item.status === "FINANCE_VALIDATED" || item.status === "PAID";
      }).length;
      const rejected = reimbursements.filter(function (item) {
        return item.status === "MANAGER_REJECTED" || item.status === "FINANCE_REJECTED";
      }).length;

      if (statTotal) {
        statTotal.textContent = String(total);
      }
      if (statPending) {
        statPending.textContent = String(pending);
      }
      if (statManagerApproved) {
        statManagerApproved.textContent = String(managerApproved);
      }
      if (statFinanceApproved) {
        statFinanceApproved.textContent = String(financeApproved);
      }
      if (statRejected) {
        statRejected.textContent = String(rejected);
      }
    }

    function renderProgress(reimbursements) {
      const progress = calculateProgress(reimbursements);
      if (progressBar) {
        progressBar.style.width = progress + "%";
      }
      if (progressLabel) {
        progressLabel.textContent = progress + "%";
      }
      if (progressHint) {
        progressHint.textContent = reimbursements.length === 0
          ? "No reimbursements yet. Submit your first reimbursement to start tracking."
          : "Progress is calculated from submitted to finance-validated states.";
      }
    }

    function renderTable(reimbursements) {
      if (reimbursements.length === 0) {
        tableBody.innerHTML = "<tr><td colspan='6' class='text-muted'>No reimbursements found.</td></tr>";
        return;
      }

      tableBody.innerHTML = "";
      reimbursements.forEach(function (item) {
        const receiptCount = Array.isArray(item.receipts) ? item.receipts.length : 0;
        const receiptLabel = receiptCount === 0 ? "No receipts" : (receiptCount + " uploaded");
        const receiptButton = "<button class='btn btn-sm btn-outline-secondary employee-view-receipts-btn' data-id='" + item.id + "' type='button'>" + receiptLabel + "</button>";
        const actionHtml = isEmployeeActionableStatus(item.status)
          ? "<div class='d-flex gap-2'>" +
              "<button class='btn btn-sm btn-outline-primary employee-edit-btn' data-id='" + item.id + "' type='button'>Edit</button>" +
              "<button class='btn btn-sm btn-outline-danger employee-delete-btn' data-id='" + item.id + "' type='button'>Delete</button>" +
            "</div>"
          : "-";

        const row = document.createElement("tr");
        row.innerHTML =
          "<td>#" + item.id + "</td>" +
          "<td>" + (item.title || "") + "</td>" +
          "<td><span class='badge text-bg-light border'>" + statusLabel(item.status) + "</span></td>" +
          "<td>" + formatAmount(item) + "</td>" +
          "<td>" + receiptButton + "</td>" +
          "<td>" + actionHtml + "</td>";
        tableBody.appendChild(row);
      });
    }

    function bindRowActions(reimbursements) {
      const itemMap = new Map();
      reimbursements.forEach(function (item) {
        itemMap.set(String(item.id), item);
      });

      const editButtons = tableBody.querySelectorAll(".employee-edit-btn");
      editButtons.forEach(function (button) {
        button.addEventListener("click", async function () {
          const id = button.getAttribute("data-id");
          const item = itemMap.get(String(id));
          if (!item) {
            return;
          }

          const updatePayload = promptForUpdate(item);
          if (!updatePayload) {
            return;
          }

          try {
            await sendJson("PUT", "/api/reimbursements/" + id, updatePayload);
            await loadDashboard();
          } catch (error) {
            window.alert(error.message);
          }
        });
      });

      const deleteButtons = tableBody.querySelectorAll(".employee-delete-btn");
      deleteButtons.forEach(function (button) {
        button.addEventListener("click", async function () {
          const id = button.getAttribute("data-id");
          const shouldDelete = window.confirm("Delete reimbursement #" + id + "?");
          if (!shouldDelete) {
            return;
          }

          try {
            await sendJson("DELETE", "/api/reimbursements/" + id);
            await loadDashboard();
          } catch (error) {
            window.alert(error.message);
          }
        });
      });

      const viewReceiptButtons = tableBody.querySelectorAll(".employee-view-receipts-btn");
      viewReceiptButtons.forEach(function (button) {
        button.addEventListener("click", async function () {
          const id = button.getAttribute("data-id");
          const item = itemMap.get(String(id));
          if (!item) {
            return;
          }
          await openReceiptPreviewModal(item.id, item.receipts || []);
        });
      });
    }

    async function loadDashboard() {
      try {
        const reimbursements = await getJson("/api/reimbursements/my");
        const session = getSession();
        const normalizedEmail = session && session.email ? String(session.email).toLowerCase() : "";
        const allItems = Array.isArray(reimbursements) ? reimbursements : [];
        const items = normalizedEmail
          ? allItems.filter(function (item) {
              return String(item.employeeEmail || "").toLowerCase() === normalizedEmail;
            })
          : allItems;
        renderStats(items);
        renderProgress(items);
        renderTable(items);
        bindRowActions(items);
      } catch (error) {
        tableBody.innerHTML = "<tr><td colspan='6' class='text-danger'>Unable to load reimbursements.</td></tr>";
        if (progressHint) {
          progressHint.textContent = "Unable to load dashboard data right now.";
        }
      }
    }

    loadDashboard();
  }

  function bindUploadPreview() {
    const filesInput = document.getElementById("receiptFiles");
    const reimbursementSelect = document.getElementById("reimbursementId");
    const receiptDateInput = document.getElementById("receiptDate");
    if (!filesInput || !reimbursementSelect || !receiptDateInput) {
      return;
    }

    const uploadTravelContext = document.getElementById("uploadTravelContext");
    const receiptsTableBody = document.getElementById("uploadedReceiptsTableBody");
    const session = getSession();
    const canEditReceipts = hasRole(session, "EMPLOYEE") || hasRole(session, "SYSTEM_ADMIN");

    let reimbursementMap = new Map();

    function renderReceiptsTable(receipts) {
      if (!receiptsTableBody) {
        return;
      }

      if (!Array.isArray(receipts) || receipts.length === 0) {
        receiptsTableBody.innerHTML = "<tr><td colspan='4' class='text-muted'>No uploaded receipts for this reimbursement.</td></tr>";
        return;
      }

      receiptsTableBody.innerHTML = "";
      receipts.forEach(function (receipt) {
        const row = document.createElement("tr");
        row.innerHTML =
          "<td>#" + receipt.id + "</td>" +
          "<td>" + (receipt.originalFilename || "") + "</td>" +
          "<td><input class='form-control form-control-sm receipt-date-input' data-id='" + receipt.id + "' type='date' value='" + (receipt.receiptDate || "") + "'" + (canEditReceipts ? "" : " disabled") + "></td>" +
          "<td>" +
            (canEditReceipts
              ? "<div class='d-flex gap-2'><input class='form-control form-control-sm receipt-file-input' data-id='" + receipt.id + "' type='file' accept='.pdf,image/png,image/jpeg'><button class='btn btn-sm btn-outline-primary receipt-save-btn' data-id='" + receipt.id + "' type='button'>Save</button></div>"
              : "<span class='text-muted'>View only</span>") +
          "</td>";
        receiptsTableBody.appendChild(row);
      });

      if (!canEditReceipts) {
        return;
      }

      const saveButtons = receiptsTableBody.querySelectorAll(".receipt-save-btn");
      saveButtons.forEach(function (button) {
        button.addEventListener("click", async function () {
          const receiptId = button.getAttribute("data-id");
          const dateInput = receiptsTableBody.querySelector(".receipt-date-input[data-id='" + receiptId + "']");
          const fileInput = receiptsTableBody.querySelector(".receipt-file-input[data-id='" + receiptId + "']");
          const reimbursementId = reimbursementSelect.value;

          if (!reimbursementId) {
            showMessage("uploadMessage", "Please select a reimbursement first.", "danger");
            return;
          }

          const formData = new FormData();
          if (dateInput && dateInput.value) {
            formData.append("receiptDate", dateInput.value);
          }
          if (fileInput && fileInput.files && fileInput.files.length > 0) {
            formData.append("file", fileInput.files[0]);
          }

          if (!formData.has("receiptDate") && !formData.has("file")) {
            showMessage("uploadMessage", "Choose a new receipt date or replacement file before saving.", "danger");
            return;
          }

          try {
            const token = getToken();
            const response = await fetch("/api/reimbursements/" + reimbursementId + "/receipts/" + receiptId, {
              method: "POST",
              headers: token ? { Authorization: "Bearer " + token } : {},
              body: formData
            });

            const contentType = response.headers.get("content-type") || "";
            const body = contentType.includes("application/json") ? await response.json() : await response.text();

            if (!response.ok) {
              const message = typeof body === "string" ? body : (body.error || "Receipt update failed");
              throw new Error(message);
            }

            showMessage("uploadMessage", "Receipt #" + receiptId + " updated.", "success");
            await loadReceiptsForSelection();
          } catch (error) {
            showMessage("uploadMessage", error.message, "danger");
          }
        });
      });
    }

    async function loadReceiptsForSelection() {
      if (!receiptsTableBody) {
        return;
      }
      const reimbursementId = reimbursementSelect.value;
      if (!reimbursementId) {
        receiptsTableBody.innerHTML = "<tr><td colspan='4' class='text-muted'>Select a reimbursement to view uploaded receipts.</td></tr>";
        return;
      }

      try {
        const receipts = await getJson("/api/reimbursements/" + reimbursementId + "/receipts");
        renderReceiptsTable(receipts);
      } catch (error) {
        receiptsTableBody.innerHTML = "<tr><td colspan='4' class='text-danger'>Unable to load receipts for this reimbursement.</td></tr>";
      }
    }

    function updateTravelContext() {
      if (!uploadTravelContext) {
        return;
      }
      const selectedId = reimbursementSelect.value;
      const selected = reimbursementMap.get(selectedId);
      if (!selected) {
        uploadTravelContext.textContent = "Select a reimbursement to link receipts with your trip.";
        receiptDateInput.value = "";
        receiptDateInput.removeAttribute("min");
        receiptDateInput.removeAttribute("max");
        loadReceiptsForSelection();
        return;
      }

      receiptDateInput.min = selected.tripStartDate;
      receiptDateInput.max = selected.tripEndDate;
      if (!receiptDateInput.value || receiptDateInput.value < selected.tripStartDate || receiptDateInput.value > selected.tripEndDate) {
        receiptDateInput.value = selected.tripStartDate;
      }

      uploadTravelContext.textContent =
        "Linked trip: " + selected.tripStartDate + " to " + selected.tripEndDate +
        " | " + selected.title + " | Status: " + selected.status;
      loadReceiptsForSelection();
    }

    async function loadReimbursements() {
      try {
        const reimbursements = await getJson("/api/reimbursements/uploadable");
        reimbursementMap = new Map();
        reimbursementSelect.innerHTML = "";

        if (!Array.isArray(reimbursements) || reimbursements.length === 0) {
          reimbursementSelect.innerHTML = "<option value=''>No reimbursements found.</option>";
          reimbursementSelect.disabled = true;
          if (receiptsTableBody) {
            receiptsTableBody.innerHTML = "<tr><td colspan='4' class='text-muted'>No reimbursements available for receipts.</td></tr>";
          }
          updateTravelContext();
          return;
        }

        reimbursementSelect.disabled = false;
        reimbursementSelect.insertAdjacentHTML("beforeend", "<option value=''>Select reimbursement</option>");

        reimbursements.forEach(function (item) {
          const id = String(item.id);
          reimbursementMap.set(id, item);
          const option = document.createElement("option");
          option.value = id;
          option.textContent =
            "#" + item.id + " - " + item.title + " - " + (item.employeeEmail || "") + " (" + item.tripStartDate + " to " + item.tripEndDate + ")";
          reimbursementSelect.appendChild(option);
        });

        reimbursementSelect.value = String(reimbursements[0].id);
        updateTravelContext();
      } catch (error) {
        reimbursementSelect.innerHTML = "<option value=''>Unable to load reimbursements</option>";
        reimbursementSelect.disabled = true;
        showMessage("uploadMessage", error.message, "danger");
        if (receiptsTableBody) {
          receiptsTableBody.innerHTML = "<tr><td colspan='4' class='text-danger'>Unable to load receipts panel.</td></tr>";
        }
        updateTravelContext();
      }
    }

    reimbursementSelect.addEventListener("change", updateTravelContext);
    filesInput.addEventListener("change", function () {
      const list = document.getElementById("filePreview");
      list.innerHTML = "";
      Array.from(filesInput.files).forEach(function (file) {
        const item = document.createElement("li");
        item.className = "list-group-item";
        item.textContent = file.name + " (" + Math.round(file.size / 1024) + " KB)";
        list.appendChild(item);
      });
    });

    const uploadForm = document.getElementById("uploadReceiptsForm");
    uploadForm.addEventListener("submit", async function (event) {
      event.preventDefault();
      if (!reimbursementSelect.value) {
        showMessage("uploadMessage", "Please select a reimbursement.", "danger");
        return;
      }

      if (!filesInput.files || filesInput.files.length === 0) {
        showMessage("uploadMessage", "Please choose at least one file.", "danger");
        return;
      }
      if (!receiptDateInput.value) {
        showMessage("uploadMessage", "Please select receipt date.", "danger");
        return;
      }

      try {
        const formData = new FormData();
        formData.append("receiptDate", receiptDateInput.value);
        Array.from(filesInput.files).forEach(function (file) {
          formData.append("files", file);
        });

        const token = getToken();
        const response = await fetch("/api/reimbursements/" + reimbursementSelect.value + "/receipts", {
          method: "POST",
          headers: token ? { Authorization: "Bearer " + token } : {},
          body: formData
        });

        const contentType = response.headers.get("content-type") || "";
        const body = contentType.includes("application/json") ? await response.json() : await response.text();

        if (!response.ok) {
          const message = typeof body === "string" ? body : (body.error || "Upload failed");
          throw new Error(message);
        }

        showMessage(
          "uploadMessage",
          "Uploaded " + body.uploadedCount + " receipt(s) for " + receiptDateInput.value + " to reimbursement #" + body.reimbursementId,
          "success"
        );
        uploadForm.reset();
        document.getElementById("filePreview").innerHTML = "";
        updateTravelContext();
        await loadReceiptsForSelection();
      } catch (error) {
        showMessage("uploadMessage", error.message, "danger");
      }
    });

    loadReimbursements();
  }

  function bindManagerReview() {
    const form = document.getElementById("managerReviewForm");
    if (!form) {
      return;
    }

    const reimbursementSelect = document.getElementById("managerReimbursementSelect");
    const queueContext = document.getElementById("managerQueueContext");
    const selectedSummary = document.getElementById("managerSelectedSummary");
    const receiptCountLabel = document.getElementById("managerReceiptCount");
    const viewReceiptsButton = document.getElementById("managerViewReceiptsBtn");
    const submitButton = form.querySelector("button[type='submit']");

    let queueMap = new Map();

    function renderSelectedSummary() {
      if (!selectedSummary) {
        return;
      }

      const selectedId = reimbursementSelect.value;
      const item = queueMap.get(selectedId);
      if (!item) {
        selectedSummary.textContent = "No reimbursement selected.";
        if (receiptCountLabel) {
          receiptCountLabel.textContent = "Receipts: 0";
        }
        if (viewReceiptsButton) {
          viewReceiptsButton.disabled = true;
        }
        if (queueContext) {
          queueContext.textContent = "Select an item from the queue to approve or reject.";
        }
        return;
      }

      selectedSummary.textContent =
        "#" + item.id +
        " | Employee: " + (item.employeeEmail || "-") +
        " | Trip: " + item.tripStartDate + " to " + item.tripEndDate +
        " | Total: " + item.currency + " " + Number(item.totalAmount || 0).toFixed(2) +
        " | Title: " + (item.title || "");

      const receiptCount = Array.isArray(item.receipts) ? item.receipts.length : 0;
      if (receiptCountLabel) {
        receiptCountLabel.textContent = "Receipts: " + receiptCount;
      }
      if (viewReceiptsButton) {
        viewReceiptsButton.disabled = false;
      }

      if (queueContext) {
        queueContext.textContent = "Queue status: " + item.status;
      }
    }

    async function loadManagerQueue() {
      try {
        const items = await getJson("/api/reimbursements/manager/queue");
        const list = Array.isArray(items) ? items : [];
        queueMap = new Map();

        reimbursementSelect.innerHTML = "";
        if (list.length === 0) {
          reimbursementSelect.innerHTML = "<option value=''>No submitted reimbursements awaiting manager review.</option>";
          reimbursementSelect.disabled = true;
          if (submitButton) {
            submitButton.disabled = true;
          }
          renderSelectedSummary();
          return;
        }

        reimbursementSelect.disabled = false;
        if (submitButton) {
          submitButton.disabled = false;
        }

        list.forEach(function (item) {
          const id = String(item.id);
          queueMap.set(id, item);
          const option = document.createElement("option");
          option.value = id;
          option.textContent =
            "#" + item.id + " - " + item.title + " - " + item.employeeEmail + " (" + item.tripStartDate + " to " + item.tripEndDate + ")";
          reimbursementSelect.appendChild(option);
        });

        reimbursementSelect.value = String(list[0].id);
        renderSelectedSummary();
      } catch (error) {
        reimbursementSelect.innerHTML = "<option value=''>Unable to load manager queue</option>";
        reimbursementSelect.disabled = true;
        if (submitButton) {
          submitButton.disabled = true;
        }
        showMessage("managerReviewMessage", error.message, "danger");
      }
    }

    reimbursementSelect.addEventListener("change", renderSelectedSummary);

    if (viewReceiptsButton) {
      viewReceiptsButton.addEventListener("click", async function () {
        const selectedId = reimbursementSelect.value;
        const item = queueMap.get(selectedId);
        if (!item) {
          return;
        }
        await openReceiptPreviewModal(item.id, item.receipts || []);
      });
    }

    form.addEventListener("submit", async function (event) {
      event.preventDefault();
      const reimbursementId = reimbursementSelect.value;
      if (!reimbursementId) {
        showMessage("managerReviewMessage", "Please select a reimbursement from the queue.", "danger");
        return;
      }
      try {
        await postJson("/api/reimbursements/" + reimbursementId + "/approve", {
          decision: document.getElementById("managerDecision").value,
          comments: document.getElementById("managerComments").value
        });
        showMessage("managerReviewMessage", "Manager decision submitted.", "success");
        document.getElementById("managerComments").value = "";
        await loadManagerQueue();
      } catch (error) {
        showMessage("managerReviewMessage", error.message, "danger");
      }
    });

    loadManagerQueue();
  }

  function bindFinanceDecision() {
    const form = document.getElementById("financeValidateForm");
    if (!form) {
      return;
    }

    const reimbursementSelect = document.getElementById("financeReimbursementSelect");
    const queueContext = document.getElementById("financeQueueContext");
    const selectedSummary = document.getElementById("financeSelectedSummary");
    const receiptCountLabel = document.getElementById("financeReceiptCount");
    const viewReceiptsButton = document.getElementById("financeViewReceiptsBtn");
    const submitButton = form.querySelector("button[type='submit']");

    let queueMap = new Map();

    function renderSelectedSummary() {
      if (!selectedSummary) {
        return;
      }

      const selectedId = reimbursementSelect.value;
      const item = queueMap.get(selectedId);
      if (!item) {
        selectedSummary.textContent = "No reimbursement selected.";
        if (receiptCountLabel) {
          receiptCountLabel.textContent = "Receipts: 0";
        }
        if (viewReceiptsButton) {
          viewReceiptsButton.disabled = true;
        }
        if (queueContext) {
          queueContext.textContent = "Select an item from the queue to validate or reject.";
        }
        return;
      }

      selectedSummary.textContent =
        "#" + item.id +
        " | Employee: " + (item.employeeEmail || "-") +
        " | Manager: " + (item.managerEmail || "-") +
        " | Trip: " + item.tripStartDate + " to " + item.tripEndDate +
        " | Total: " + item.currency + " " + Number(item.totalAmount || 0).toFixed(2) +
        " | Title: " + (item.title || "");

      const receiptCount = Array.isArray(item.receipts) ? item.receipts.length : 0;
      if (receiptCountLabel) {
        receiptCountLabel.textContent = "Receipts: " + receiptCount;
      }
      if (viewReceiptsButton) {
        viewReceiptsButton.disabled = false;
      }

      if (queueContext) {
        queueContext.textContent = "Queue status: " + item.status;
      }
    }

    async function loadFinanceQueue() {
      try {
        const items = await getJson("/api/reimbursements/finance/queue");
        const list = Array.isArray(items) ? items : [];
        queueMap = new Map();

        reimbursementSelect.innerHTML = "";
        if (list.length === 0) {
          reimbursementSelect.innerHTML = "<option value=''>No manager-approved reimbursements awaiting finance review.</option>";
          reimbursementSelect.disabled = true;
          if (submitButton) {
            submitButton.disabled = true;
          }
          renderSelectedSummary();
          return;
        }

        reimbursementSelect.disabled = false;
        if (submitButton) {
          submitButton.disabled = false;
        }

        list.forEach(function (item) {
          const id = String(item.id);
          queueMap.set(id, item);
          const option = document.createElement("option");
          option.value = id;
          option.textContent =
            "#" + item.id + " - " + item.title + " - " + item.employeeEmail + " (" + item.tripStartDate + " to " + item.tripEndDate + ")";
          reimbursementSelect.appendChild(option);
        });

        reimbursementSelect.value = String(list[0].id);
        renderSelectedSummary();
      } catch (error) {
        reimbursementSelect.innerHTML = "<option value=''>Unable to load finance queue</option>";
        reimbursementSelect.disabled = true;
        if (submitButton) {
          submitButton.disabled = true;
        }
        showMessage("financeValidateMessage", error.message, "danger");
      }
    }

    reimbursementSelect.addEventListener("change", renderSelectedSummary);

    if (viewReceiptsButton) {
      viewReceiptsButton.addEventListener("click", async function () {
        const selectedId = reimbursementSelect.value;
        const item = queueMap.get(selectedId);
        if (!item) {
          return;
        }
        await openReceiptPreviewModal(item.id, item.receipts || []);
      });
    }

    form.addEventListener("submit", async function (event) {
      event.preventDefault();
      const reimbursementId = reimbursementSelect.value;
      if (!reimbursementId) {
        showMessage("financeValidateMessage", "Please select a reimbursement from the queue.", "danger");
        return;
      }
      try {
        await postJson("/api/reimbursements/" + reimbursementId + "/finance-validate", {
          decision: document.getElementById("financeDecision").value,
          comments: document.getElementById("financeComments").value
        });
        showMessage("financeValidateMessage", "Finance decision submitted.", "success");
        document.getElementById("financeComments").value = "";
        await loadFinanceQueue();
      } catch (error) {
        showMessage("financeValidateMessage", error.message, "danger");
      }
    });

    loadFinanceQueue();
  }

  function bindAiPanel() {
    const extractForm = document.getElementById("extractForm");
    const summarizeForm = document.getElementById("summarizeForm");
    const fraudForm = document.getElementById("fraudForm");
    const fraudFallbackMessage = document.getElementById("fraudFallbackMessage");

    if (!extractForm || !summarizeForm || !fraudForm) {
      return;
    }

    function showFraudStatus(message, type) {
      if (!fraudFallbackMessage) {
        return;
      }
      fraudFallbackMessage.classList.remove("d-none", "alert-success", "alert-warning", "alert-danger", "alert-info");
      fraudFallbackMessage.classList.add("alert-" + type);
      fraudFallbackMessage.textContent = message;
    }

    extractForm.addEventListener("submit", async function (event) {
      event.preventDefault();
      const submitButton = extractForm.querySelector("button[type='submit']");
      const originalLabel = submitButton ? submitButton.textContent : "Run Extract";

      if (submitButton) {
        submitButton.disabled = true;
        submitButton.textContent = "Running Extract...";
      }

      document.getElementById("extractOutput").textContent = "Run Extract is in progress...";

      try {
        const response = await postJson("/api/ai/extract", {
          receiptText: document.getElementById("extractReceiptText").value
        });
        document.getElementById("extractOutput").textContent = JSON.stringify(response, null, 2);
      } catch (error) {
        document.getElementById("extractOutput").textContent = "Error: " + error.message;
      } finally {
        if (submitButton) {
          submitButton.disabled = false;
          submitButton.textContent = originalLabel;
        }
      }
    });

    summarizeForm.addEventListener("submit", async function (event) {
      event.preventDefault();
      const submitButton = summarizeForm.querySelector("button[type='submit']");
      const originalLabel = submitButton ? submitButton.textContent : "Generate Summary";

      if (submitButton) {
        submitButton.disabled = true;
        submitButton.textContent = "Generating Summary...";
      }

      document.getElementById("summaryOutput").textContent = "Generate Summary is in progress...";

      try {
        const response = await postJson("/api/ai/summarize", {
          reimbursementDetails: document.getElementById("summaryInput").value
        });
        document.getElementById("summaryOutput").textContent = JSON.stringify(response, null, 2);
      } catch (error) {
        document.getElementById("summaryOutput").textContent = "Error: " + error.message;
      } finally {
        if (submitButton) {
          submitButton.disabled = false;
          submitButton.textContent = originalLabel;
        }
      }
    });

    fraudForm.addEventListener("submit", async function (event) {
      event.preventDefault();
      const submitButton = fraudForm.querySelector("button[type='submit']");
      const originalLabel = submitButton ? submitButton.textContent : "Run Fraud Check";

      if (submitButton) {
        submitButton.disabled = true;
        submitButton.textContent = "Running Fraud Check...";
      }

      document.getElementById("fraudOutput").textContent = "Run Fraud Check is in progress...";
      showFraudStatus("Run Fraud Check is in progress...", "info");

      try {
        const response = await postJson("/api/ai/fraud-check", {
          entityType: document.getElementById("fraudEntityType").value,
          contentText: document.getElementById("fraudContentText").value,
          topK: 5
        });
        document.getElementById("fraudOutput").textContent = JSON.stringify(response, null, 2);

        if (response && response.fallbackUsed) {
          showFraudStatus(
            "Fraud check ran in fallback mode. Embedding/similarity model is unavailable, so results use limited analysis.",
            "warning"
          );
        } else {
          showFraudStatus("Fraud check completed with full model analysis.", "success");
        }
      } catch (error) {
        document.getElementById("fraudOutput").textContent = "Error: " + error.message;
        showFraudStatus("Fraud check failed: " + error.message, "danger");
      } finally {
        if (submitButton) {
          submitButton.disabled = false;
          submitButton.textContent = originalLabel;
        }
      }
    });
  }

  applyWelcomeAndNavigation();
  guardCurrentPageByRole();
  bindLogin();
  bindRegister();
  bindLogout();
  bindDailyExpenseRows();
  bindSubmitReimbursement();
  bindUploadPreview();
  bindManagerReview();
  bindFinanceDecision();
  bindAiPanel();
  bindEmployeeDashboard();
})();
