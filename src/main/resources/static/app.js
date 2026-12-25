// Shared controls and HTTP helpers
const $ = (selector, root = document) => root.querySelector(selector);
const view = $("#view"),
  panel = $("#panel"),
  confirmBox = $("#confirm");
const pages = {
  overview: "Overview",
  tickets: "All Tickets",
  employees: "Employees",
  reports: "Reports",
};
const priorities = ["Critical", "High", "Medium", "Low"],
  statuses = ["Open", "In Progress", "Resolved"];
const categories = ["Hardware", "Software", "Network", "Access and Login", "Email", "Other"];
const departments = ["Engineering", "Human Resources", "Finance", "Operations", "Sales"];
const colors = ["#e4505f", "#ed9136", "#e8b32e", "#7c91ac"];
const tones = ["#5766cc", "#3271e6", "#e5951b", "#129b78"];
let route,
  chart,
  version = 0,
  timer,
  toastTimer,
  attention = false,
  editId = 0;
let filters = {},
  directory = {},
  range = {};
const icon = (name) => `<i data-lucide="${name}"></i>`;
const icons = () => {
  lucide.createIcons();
  document.querySelectorAll("svg[data-lucide]").forEach((n) => {
    n.removeAttribute("data-lucide");
    n.setAttribute("aria-hidden", "true");
  });
};
const esc = (value) =>
  String(value ?? "").replace(
    /[&<>"']/g,
    (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c],
  );
const query = (obj) =>
  new URLSearchParams(Object.entries(obj).filter(([, v]) => v !== "" && v != null)).toString();
const date = (value, time = false) =>
  new Date(value.replace(" ", "T") + (value.length === 10 ? "T12:00:00" : "")).toLocaleString("en-US", {
    month: "short",
    day: "numeric",
    year: "numeric",
    ...(time ? { hour: "numeric", minute: "2-digit" } : {}),
  });
const rid = (t) => "RD-" + t.ticketId;
function avatar(e) {
  const color = ["#4161ae", "#8a4bb3", "#a35824", "#17705f", "#a3496b"][e.employeeId % 5];
  const initials = e.name
    .split(/\s+/)
    .slice(0, 2)
    .map((s) => s[0])
    .join("")
    .toUpperCase();
  return `<span class="person" title="${esc(e.name)}"><span class="avatar" style="--c:${color}">${esc(initials)}</span><span class="truncate">${esc(e.name)}</span></span>`;
}
const status = (s) =>
  `<span class="status" style="--c:${["#2863d4", "#a36107", "#087c5e"][statuses.indexOf(s)]}"><i class="dot"></i>${esc(s)}</span>`;
function priority(p) {
  const i = priorities.indexOf(p);
  return `<span class="priority" style="--c:${colors[i]}">${icon(["circle-alert", "chevrons-up", "equal", "chevrons-down"][i])}${esc(p)}</span>`;
}
const btn = (act, label, name = "", cls = "", id = "") =>
  `<button type="button" data-act="${act}" data-id="${id}" class="${cls}" ${cls.includes("icon") ? `title="${label}" aria-label="${label}"` : ""}>${name ? icon(name) : ""}${cls.includes("icon") ? "" : label}</button>`;
const opts = (items, current) =>
  items
    .map((item) => {
      const [value, label] = Array.isArray(item) ? item : [item, item];
      return `<option value="${esc(value)}" ${String(value) === String(current) ? "selected" : ""}>${esc(label)}</option>`;
    })
    .join("");
const select = (key, label, items, current) =>
  `<select name="${key}" aria-label="${label}" class="${current ? "active" : ""}">${opts([["", label], ...items], current)}</select>`;
const search = (placeholder, value) =>
  `<label class="searchfield">${icon("search")}<input type="search" name="q" aria-label="${placeholder}" maxlength="140" placeholder="${placeholder}" value="${esc(value)}"></label>`;
const tab = (act, id, label, active, count) =>
  `<button class="tab" data-act="${act}" data-id="${id}" aria-pressed="${active}">${label}${count != null ? `<span class="count">${count}</span>` : ""}</button>`;
const empty = (title, text = "", action = "") =>
  `<div class="empty">${icon("inbox")}<h3>${esc(title)}</h3>${esc(text)}${action ? `<div>${action}</div>` : ""}</div>`;
const loading =
  '<div role="status" aria-label="Loading"><div class="skeleton"></div><div class="skeleton"></div></div>';
async function api(path, method = "GET", data) {
  let res;
  try {
    res = await fetch("/api/" + path, {
      method,
      ...(data ? { headers: { "Content-Type": "application/json" }, body: JSON.stringify(data) } : {}),
    });
  } catch {
    throw Error("Cannot reach ResolveDesk. Check the Java server and try again.");
  }
  if (res.status === 204) return;
  const body = await res.json();
  if (!res.ok) throw Object.assign(new Error(body.error), { field: body.field });
  return body;
}
function toast(text) {
  clearTimeout(toastTimer);
  $("#toast").innerHTML = icon("circle-check") + esc(text);
  icons();
  toastTimer = setTimeout(() => $("#toast").replaceChildren(), 3000);
}
// Workspace views
function tickets(items, full = false) {
  if (!items.length) return empty("No tickets found", "Try changing your search or filters.");
  return `<div class="scroll"><table class="${full ? "full" : ""}"><thead><tr><th>Ticket ID</th><th>Issue title</th><th>Employee</th>${full ? "<th>Department</th><th>Category</th>" : ""}<th>Priority</th><th>Status</th><th>Created</th>${full ? '<th aria-label="Actions"></th>' : ""}</tr></thead>
<tbody>${items
    .map(
      (t) => `<tr data-act="ticket" data-id="${t.ticketId}">
<td class="id">${rid(t)}</td><td class="issue"><button class="title ghost" title="${esc(t.title)}">${esc(t.title)}</button></td>
<td>${avatar(t)}</td>${full ? `<td class="extra">${esc(t.department)}</td><td class="extra">${esc(t.category)}</td>` : ""}
<td>${priority(t.priority)}</td><td class="mobileStatus">${status(t.status)}</td><td class="extra" title="${date(t.createdAt, true)}">${date(t.createdAt)}</td>
${full ? `<td class="extra">${btn("editTicket", "Edit " + rid(t), "pencil", "ghost icon", t.ticketId)}</td>` : ""}</tr>`,
    )
    .join("")}</tbody></table></div>`;
}
function bars(title, group, total, keys = Object.keys(group), type = "") {
  return `<section class="card distribution"><h2>${title}</h2>${
    !total
      ? empty("No tickets in this period")
      : `<div class="bars">${keys
          .map((key, i) => {
            const number = group[key] || 0,
              pct = (100 * number) / total;
            return `<div class="barrow" style="--c:${type === "priority" ? colors[i] : type === "status" ? tones[i + 1] : "#5278e8"}">${type === "priority" ? priority(key) : `<span>${esc(key)}</span>`}<strong>${number}</strong><small>${Math.round(pct)}%</small><div class="track"><div style="width:${pct}%"></div></div></div>`;
          })
          .join("")}</div>`
  }</section>`;
}
function spark(numbers) {
  const max = Math.max(1, ...numbers);
  const points = numbers.map((v, i) => [i * 16, 28 - (24 * v) / max]);
  let path = `M${points[0].join(" ")}`;
  points.slice(1).forEach(([x, y], i) => (path += ` C${x - 8} ${points[i][1]} ${x - 8} ${y} ${x} ${y}`));
  return `<svg class="spark" viewBox="0 0 96 32" aria-hidden="true"><path d="${path} L96 32 H0Z" fill="var(--c)" opacity=".065"/><path d="${path}" fill="none" stroke="var(--c)" stroke-linecap="round" stroke-width="2"/></svg>`;
}
function overview(d) {
  const days = Array.from({ length: 7 }, (_, i) => {
    const day = new Date(Date.parse(d.today) - (6 - i) * 86400000).toISOString().slice(0, 10);
    const data = d.activity.find((r) => r.day === day) || {
      Open: 0,
      "In Progress": 0,
      Resolved: 0,
      finished: 0,
    };
    return { ...data, day, total: data.Open + data["In Progress"] + data.Resolved };
  });
  const queue = attention ? d.urgent : d.recent;
  view.innerHTML = `<div class="heading"><h1>Overview</h1><div class="inline date">${icon("calendar-days")}${new Date(d.today + "T12:00").toLocaleDateString("en-US", { weekday: "long", month: "short", day: "numeric", year: "numeric" })}</div></div>
<section class="metrics card">${["", ...statuses]
    .map(
      (
        s,
        i,
      ) => `<button class="metric" data-act="metric" data-id="${s}" style="--c:${tones[i]}" title="All-time count · Line shows daily creations over the past week by current status">
<span class="inline"><span class="tile">${icon(["layers", "circle-dot", "circle-dashed", "circle-check"][i])}</span>${["Total tickets", "Open tickets", "In progress", "Resolved"][i]}</span>
<strong>${i ? d.status[s] || 0 : d.total}</strong>${spark(days.map((r) => r[s || "total"]))}</button>`,
    )
    .join("")}</section>
<div class="charts"><section class="card chart"><div class="row"><h2>Ticket activity</h2><div class="legend"><span><i class="dot" style="--c:#3869ea"></i>Created</span><span><i class="dot" style="--c:#10a381"></i>Resolved</span></div></div>
<div class="chartbox"><canvas role="img" aria-label="${days.map((x) => `${x.day}, ${x.total} created, ${x.finished} resolved`).join(". ")}"></canvas></div></section>
${bars("Tickets by priority", d.priority, d.total, priorities, "priority")}</div>
<section class="card queue"><div class="row"><div class="tabs">${tab("queue", "recent", "Recent tickets", !attention)}${tab("queue", "urgent", icon("triangle-alert") + "Needs attention", attention, d.urgent.total)}</div>
<button class="link" aria-label="View all tickets" data-act="all"><span>View all tickets</span>${icon("arrow-right")}</button></div><div id="queue">${queue.items.length ? tickets(queue.items) : empty(attention ? "No urgent tickets" : "No tickets yet", attention ? "No unresolved high or critical issues." : "Create a ticket to get started.")}</div></section>`;
  const font = { family: "Inter", size: 11 };
  chart = new Chart($("canvas"), {
    type: "line",
    data: {
      labels: days.map((r) =>
        new Date(r.day + "T12:00").toLocaleDateString("en-US", { month: "short", day: "numeric" }),
      ),
      datasets: ["Created", "Resolved"].map((label, i) => {
        const color = i ? "#10a381" : "#3869ea";
        return {
          label,
          data: days.map((r) => (i ? r.finished : r.total)),
          borderColor: color,
          backgroundColor: color,
          borderWidth: 2.3,
          pointRadius: 3,
          pointHoverRadius: 5,
          pointBackgroundColor: "white",
          pointBorderWidth: 2,
          cubicInterpolationMode: "monotone",
        };
      }),
    },
    options: {
      maintainAspectRatio: false,
      animation: matchMedia("(prefers-reduced-motion: reduce)").matches ? false : { duration: 210 },
      interaction: { intersect: false, mode: "index" },
      plugins: { legend: { display: false }, tooltip: { padding: 11, boxPadding: 5 } },
      scales: {
        x: {
          grid: { display: false },
          border: { display: false },
          ticks: { font, color: "#647089", maxRotation: 0, padding: 8 },
        },
        y: {
          beginAtZero: true,
          suggestedMax: 4,
          ticks: { precision: 0, maxTicksLimit: 6, font, color: "#647089", padding: 10 },
          border: { display: false, dash: [4, 4] },
          grid: { color: "#e6eaf1", drawTicks: false },
        },
      },
    },
  });
}
function ticketPage(d) {
  const f = filters;
  const pages = Math.max(1, Math.ceil(d.total / d.size)),
    start = (d.page - 1) * d.size;
  view.innerHTML = `<div class="heading"><h1>All Tickets <span class="sub">${d.total} matching</span></h1></div>
<section class="card queue"><div class="row"><div class="tabs statusTabs">${["", ...statuses].map((s) => tab("status", s, s || "All tickets", (f.status || "") === s, d.counts[s || "All"] || 0)).join("")}</div></div>
<div class="tools">${search("Search tickets...", f.q)}${select("status", "Status", statuses, f.status)}${select("priority", "Priority", priorities, f.priority)}${select("category", "Category", categories, f.category)}${select("department", "Department", departments, f.department)}
<select name="sort" aria-label="Sort tickets">${opts(
    [
      ["newest", "Newest first"],
      ["oldest", "Oldest first"],
      ["priority", "Priority first"],
      ["updated", "Last updated"],
    ],
    f.sort || "newest",
  )}</select>
${f.urgent ? btn("unurgent", "Needs attention", "x") : ""}
${btn("clear", "Clear filters", "", "link")}</div>
${d.items.length ? tickets(d.items, true) : empty("No tickets found", "Change your filters or create a ticket.", btn("new", "New ticket", "plus"))}
<div class="pagebar"><span>${d.total ? start + 1 : 0}–${Math.min(start + d.size, d.total)} of ${d.total} tickets</span>
<div class="inline"><select name="size" aria-label="Page size">${opts(
    [10, 20, 50].map((v) => [v, v + " per page"]),
    d.size,
  )}</select>
<button class="icon" data-act="prev" aria-label="Previous page" ${d.page === 1 ? "disabled" : ""}>${icon("chevron-left")}</button>${d.page} / ${pages}<button class="icon" data-act="next" aria-label="Next page" ${d.page >= pages ? "disabled" : ""}>${icon("chevron-right")}</button></div></div></section>`;
}
function employees(items) {
  view.innerHTML = `<div class="heading"><h1>Employees <span class="sub">${items.length} ${items.length === 1 ? "employee" : "employees"}</span></h1>${btn("addEmployee", "Add employee", "user-plus")}</div>
<section class="card"><div class="tools" style="border:0">${search("Search name or email...", directory.q)}${select("department", "Department", departments, directory.department)}${btn("clear", "Clear filters", "", "link")}</div>
${!items.length ? empty("No employees found", "Clear filters or add an employee.") : `<div class="scroll"><table class="directory"><thead><tr><th>ID</th><th>Employee</th><th>Email</th><th>Department</th><th>Tickets</th><th aria-label="Actions"></th></tr></thead><tbody>${items.map((e) => `<tr data-act="employee" data-id="${e.employeeId}"><td class="id">EMP-${e.employeeId}</td><td><button class="ghost title">${avatar(e)}</button></td><td class="meta">${esc(e.email)}</td><td>${esc(e.department)}</td><td>${e.ticketCount}</td><td>${btn("editEmployee", "Edit " + esc(e.name), "pencil", "ghost icon", e.employeeId)}</td></tr>`).join("")}</tbody></table></div>`}</section>`;
}
function reports(d) {
  const minutes = Math.round(d.averageSeconds / 60);
  const average =
    d.averageSeconds == null
      ? "—"
      : minutes < 1
        ? "<1 min"
        : `${Math.floor(minutes / 60)}h ${minutes % 60}m`;
  view.innerHTML = `<div class="report"><div class="heading"><div><h1>Reports</h1><p>Filter by creation date, including both days. Resolution time covers resolved tickets only.</p></div>
${btn("csv", "Export CSV", "download")}</div>
<form class="range"><label>From <input name="from" type="date" min="1000-01-01" max="9999-12-30" value="${range.from || ""}"></label><label>To <input name="to" type="date" min="1000-01-01" max="9999-12-30" value="${range.to || ""}"></label><button class="primary">Apply dates</button>${btn("reset", "All time", "", "link")}<span class="error" role="alert"></span></form>
<div class="card metrics">${["Tickets created", "Resolved", "Average resolution time"].map((key, i) => `<div class="metric">${key}<strong>${esc([d.total, d.resolved, average][i])}</strong></div>`).join("")}</div>
<div class="reportgrid">${bars("By department", d.department, d.total, departments)}${bars("By category", d.category, d.total, categories)}${bars("By priority", d.priority, d.total, priorities, "priority")}${bars("By status", d.status, d.total, statuses, "status")}</div></div>`;
}

let generation = 0,
  selected = -1,
  lookupTimer;
// Modal forms, details and search
function show(html, cls = "drawer") {
  clearTimeout(lookupTimer);
  panel.setAttribute("aria-labelledby", "panelTitle");
  panel.removeAttribute("aria-label");
  panel.className = cls;
  panel.innerHTML = html;
  icons();
  if (!panel.open) panel.showModal();
  panel.scrollTop = 0;
  $("input:not([type=hidden]),select,textarea", panel)?.focus();
  if (!panel.contains(document.activeElement)) $("button", panel)?.focus();
}
function header(title) {
  return `<div class="row panelhead"><h2 id="panelTitle">${title}</h2>${btn("close", "Close", "x", "ghost icon")}</div>`;
}
const field = (name, label, control, wide = true) =>
  `<label class="${wide ? "span" : ""}">${label}${control}<small class="error" data-error="${name}"></small></label>`;
function input(name, label, value, max, type = "text", placeholder = "") {
  return field(
    name,
    label,
    `<input name="${name}" type="${type}" value="${esc(value)}" maxlength="${max}" required placeholder="${placeholder}">`,
  );
}
const area = (key, label, value, required = false) =>
  field(
    key,
    label,
    `<textarea name="${key}" maxlength="4000" rows="${required ? 5 : 3}" ${required ? 'required placeholder="What happened? Include any steps you’ve tried."' : 'placeholder="How was the issue handled?"'}>${esc(value)}</textarea>`,
  );
function dropdown(name, label, list, value, wide = false) {
  return field(name, label, `<select required name="${name}">${opts(list, value)}</select>`, wide);
}
function editor(kind, id, fields, submit) {
  editId = id;
  show(`${header(id ? "Edit " + (kind === "tickets" ? "RD-" + id : "employee") : kind === "tickets" ? "New ticket" : "Add employee")}
<form data-kind="${kind}" novalidate><div class="fields panelbody">${fields}<div class="error span" role="alert"></div></div>
<div class="actions row">${btn("close", "Cancel")}<button class="primary">${submit}</button></div></form>`);
}
function ticketForm(people, t = {}) {
  if (!people.length)
    return show(
      header("New ticket") +
        empty(
          "Add an employee first",
          "Every ticket needs a requester.",
          btn("addEmployee", "Add employee", "user-plus", "primary"),
        ),
    );
  const names = people.map((e) => [e.employeeId, e.name + " · " + e.email]);
  editor(
    "tickets",
    t.ticketId,
    dropdown("employeeId", "Employee", [["", "Select employee"], ...names], t.employeeId, true) +
      '<small class="span" id="dept"></small>' +
      input("title", "Issue title", t.title, 140, "text", "Summarize the issue") +
      area("description", "Description", t.description, true) +
      dropdown("category", "Category", [["", "Choose category"], ...categories], t.category) +
      dropdown("priority", "Priority", priorities, t.priority || "Medium") +
      (t.ticketId
        ? dropdown("status", "Status", statuses, t.status, true) +
          area("resolutionNotes", "Resolution notes (optional)", t.resolutionNotes)
        : ""),
    t.ticketId ? "Save changes" : "Create ticket",
  );
  const pick = $("[name=employeeId]", panel);
  pick.onchange = () =>
    ($("#dept").textContent =
      people.find((e) => e.employeeId == pick.value)?.department ||
      "Department follows the employee selection.");
  pick.onchange();
}
function employeeForm(e = {}) {
  editor(
    "employees",
    e.employeeId,
    input("name", "Full name", e.name, 90) +
      input("email", "Work email", e.email, 180, "email") +
      dropdown(
        "department",
        "Department",
        [["", "Choose department"], ...departments],
        e.department,
        true,
      ),
    e.employeeId ? "Save changes" : "Add employee",
  );
}
const property = (label, value) => `<div><dt>${label}</dt><dd>${value}</dd></div>`;
function detail(t) {
  editId = t.ticketId;
  show(
    `${header(rid(t))}<div class="panelbody detail"><div><h2>${esc(t.title)}</h2><h3>Description</h3><p>${esc(t.description)}</p><h3>Resolution notes</h3><p>${esc(t.resolutionNotes || "No notes added.")}</p><dl class="times">${property("Created", date(t.createdAt, true))}${property("Last updated", date(t.updatedAt, true))}${t.resolvedAt ? property("Resolved", date(t.resolvedAt, true)) : ""}</dl></div><dl>
${property("Status", status(t.status))}${property("Priority", priority(t.priority))}${property("Employee", avatar(t))}${property("Department", esc(t.department))}${property("Category", esc(t.category))}</dl></div>
<div class="actions row">${btn("delete", "Delete", "trash-2", "ghost remove")}${btn("editTicket", "Edit ticket", "pencil", "primary", t.ticketId)}</div>`,
    "drawer wide",
  );
}
function employeeDetail(e, d) {
  show(
    header("Employee details") +
      `<div class="panelbody"><div class="row">${avatar(e)}${btn("editEmployee", "Edit employee", "pencil", "", e.employeeId)}</div><p style="overflow-wrap:anywhere;margin:12px 0 24px">${esc(e.email)} · ${esc(e.department)} · EMP-${e.employeeId}</p><h2>Tickets (${e.ticketCount})</h2></div>` +
      (d.items.length ? tickets(d.items) : empty("No tickets for this employee")) +
      `<div class="actions row">${d.page > 1 ? btn("employeePage", "Previous", "chevron-left", "", d.page - 1) : ""}${d.page * d.size < d.total ? btn("employeePage", "Next", "chevron-right", "", d.page + 1) : ""}</div>`,
    "drawer wide",
  );
  editId = e.employeeId;
}
async function loadPanel(action, id, page = 1) {
  const token = ++generation;
  show(header("Loading") + loading);
  try {
    const valid = () => token === generation && panel.open;
    if (action === "ticket") {
      const t = await api("tickets/" + id);
      if (valid()) detail(t);
    } else if (action === "new" || action === "editTicket") {
      const [people, t] = await Promise.all([api("employees"), id ? api("tickets/" + id) : {}]);
      if (valid()) ticketForm(people, t);
    } else {
      const [e, d] = await Promise.all([
        api("employees/" + id),
        action === "employee" ? api("tickets?employeeId=" + id + "&page=" + page) : null,
      ]);
      if (valid()) d ? employeeDetail(e, d) : employeeForm(e);
    }
  } catch (e) {
    if (token === generation && panel.open) show(header("Unable to load") + empty(e.message));
  }
}
function invalid(form, name, message) {
  const hint = $(`[data-error="${name}"]`, form);
  if (!hint) {
    $(".error[role=alert]", form).textContent = message;
    return;
  }
  hint.textContent = message;
  const el = form.elements.namedItem(name);
  el.setAttribute("aria-invalid", "true");
}
panel.onsubmit = async (event) => {
  event.preventDefault();
  const form = event.target,
    save = $(".primary", form),
    kind = form.dataset.kind;
  if (save.disabled) return;
  const data = Object.fromEntries(new FormData(form));
  form.querySelectorAll(".error").forEach((node) => (node.textContent = ""));
  for (const el of form.elements) {
    if (!el.name) continue;
    el.removeAttribute("aria-invalid");
    if (el.required && !el.value.trim()) invalid(form, el.name, "This field is required.");
    else if (!el.validity.valid) invalid(form, el.name, el.validationMessage);
  }
  if ($("[aria-invalid]", form)) return $("[aria-invalid]", form).focus();
  save.disabled = true;
  try {
    const isEdit = !!editId;
    const saved = await api(kind + (isEdit ? "/" + editId : ""), isEdit ? "PUT" : "POST", data);
    if (form.isConnected) panel.close();
    toast((kind === "tickets" ? rid(saved) : "Employee") + (isEdit ? " updated" : " created"));
    if (!isEdit && route === kind) {
      if (kind === "tickets") filters = {};
      else directory = {};
    }
    refresh();
  } catch (e) {
    invalid(form, e.field, e.message);
    $("[aria-invalid]", form)?.focus();
  } finally {
    save.disabled = false;
  }
};
function askDelete() {
  confirmBox.innerHTML = `<div class="panelbody"><h2 id="question">Delete RD-${editId}?</h2><p style="margin-top:12px">The ticket and its resolution notes will be permanently deleted.</p><div class="error" role="alert"></div></div><div class="actions row">${btn("cancelDelete", "Cancel")}${btn("yesDelete", "Delete ticket", "trash-2", "danger")}</div>`;
  icons();
  confirmBox.showModal();
}
async function removeTicket(button) {
  button.disabled = true;
  try {
    await api("tickets/" + editId, "DELETE");
    confirmBox.close();
    panel.close();
    toast("Ticket deleted");
    refresh();
  } catch (e) {
    $(".error", confirmBox).textContent = e.message;
    button.disabled = false;
  }
}
function palette() {
  if (panel.open) return;
  show(
    `<div class="searchfield">${icon("search")}<input id="lookup" aria-label="Search tickets" placeholder="Ticket ID, issue or employee" autocomplete="off" maxlength="140"><button id="panelTitle" class="ghost" data-act="close">Esc</button></div><div id="results" aria-live="polite"></div>`,
    "palette",
  );
  panel.setAttribute("aria-label", "Search tickets");
  panel.removeAttribute("aria-labelledby");
  const input = $("#lookup"),
    box = $("#results");
  async function find() {
    const token = ++generation;
    box.innerHTML = loading;
    selected = -1;
    try {
      const d = await api("tickets?size=8&q=" + encodeURIComponent(input.value));
      if (token !== generation) return;
      box.innerHTML = d.items.length
        ? d.items
            .map(
              (t) =>
                `<button class="result" data-act="ticket" data-id="${t.ticketId}">${icon("ticket")}<div><strong class="truncate">${esc(t.title)}</strong><small>${rid(t)} · ${esc(t.name)}</small></div>${status(t.status)}</button>`,
            )
            .join("")
        : empty("No matching tickets", "Try a different title, employee or ID.");
      icons();
    } catch (e) {
      box.innerHTML = empty(e.message);
    }
  }
  input.oninput = () => {
    generation++;
    clearTimeout(lookupTimer);
    box.replaceChildren();
    lookupTimer = setTimeout(find, 200);
  };
  input.onkeydown = (e) => {
    const nodes = [...box.querySelectorAll("button")];
    if (!nodes.length) return;
    if (["ArrowDown", "ArrowUp"].includes(e.key)) {
      e.preventDefault();
      selected =
        selected < 0
          ? e.key === "ArrowDown"
            ? 0
            : nodes.length - 1
          : (selected + (e.key === "ArrowDown" ? 1 : -1) + nodes.length) % nodes.length;
      nodes.forEach((n, i) => n.classList.toggle("on", i === selected));
      nodes[selected].scrollIntoView({ block: "nearest" });
    } else if (e.key === "Enter") {
      e.preventDefault();
      nodes[Math.max(0, selected)].click();
    }
  };
  find();
}

// Navigation and event handling
let overviewData;
async function refresh(initial = false) {
  const token = ++version;
  if (initial) view.innerHTML = loading;
  view.setAttribute("aria-busy", "true");
  try {
    const endpoint = {
      overview: "dashboard",
      tickets: "tickets?" + query(filters),
      employees: "employees?" + query(directory),
      reports: "reports?" + query(range),
    }[route];
    const data = await api(endpoint);
    if (token !== version) return;
    const focus = view.contains(document.activeElement) ? document.activeElement : null;
    const pos = focus?.selectionStart;
    chart?.destroy();
    chart = null;
    if (route === "overview") {
      overviewData = data;
      overview(data);
    }
    if (route === "employees") employees(data);
    if (route === "tickets") {
      if (!data.items.length && data.page > 1) {
        filters.page = Math.max(1, Math.ceil(data.total / data.size));
        return refresh();
      }
      ticketPage(data);
    }
    if (route === "reports") reports(data);
    icons();
    if (focus?.name) {
      const target = $(`[name="${focus.name}"]`, view);
      target?.focus({ preventScroll: true });
      if (pos != null) target?.setSelectionRange(pos, pos);
    } else if (focus?.dataset.act) {
      const target = [...view.querySelectorAll("[data-act]")].find(
        (n) => n.dataset.act === focus.dataset.act && n.dataset.id === focus.dataset.id,
      );
      target?.focus({ preventScroll: true });
    }
  } catch (e) {
    if (token === version) {
      view.innerHTML = empty(
        "Unable to load workspace",
        e.message,
        btn("retry", "Try again", "rotate-cw"),
      );
      icons();
    }
  } finally {
    if (token === version) view.removeAttribute("aria-busy");
  }
}
function navigate() {
  chart?.destroy();
  chart = null;
  clearTimeout(timer);
  drawer(false);
  if (panel.open) panel.close();
  if (confirmBox.open) confirmBox.close();
  const hash = location.hash.slice(1);
  route = Object.hasOwn(pages, hash) ? hash : "overview";
  document.title = pages[route] + " · ResolveDesk";
  $("#current").textContent = pages[route];
  for (const a of document.querySelectorAll("nav a")) {
    if (a.hash === "#" + route) a.setAttribute("aria-current", "page");
    else a.removeAttribute("aria-current");
  }
  attention = false;
  window.scrollTo(0, 0);
  refresh(true);
}
function goTickets(values) {
  filters = values;
  location.hash = "tickets";
}
function drawer(open) {
  document.body.classList.toggle("open", open);
  $("#shade").hidden = !open;
  $("#shell").inert = open;
  $("#sidebar").inert = !open && matchMedia("(max-width:900px)").matches;
  if (open) $("nav a").focus();
}
$("#menu").onclick = () => drawer(true);
$("#shade").onclick = () => drawer(false);
matchMedia("(max-width:900px)").onchange = () => drawer(false);
$("nav").onclick = () => drawer(false);
$("#collapse").onclick = () => {
  const slim = document.body.classList.toggle("slim");
  $("#collapse").setAttribute(
    "aria-label",
    ($("#collapse").title = slim ? "Expand sidebar" : "Collapse sidebar"),
  );
  $("#collapse span").textContent = slim ? "Expand sidebar" : "Collapse sidebar";
};
$("#global").onclick = palette;
document.addEventListener("keydown", (e) => {
  if (e.key === "Escape" && document.body.classList.contains("open")) {
    drawer(false);
    $("#menu").focus();
  }
  if (panel.open || confirmBox.open || document.body.classList.contains("open")) return;
  if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "k") {
    e.preventDefault();
    palette();
  }
  if (
    !e.ctrlKey &&
    !e.metaKey &&
    !e.altKey &&
    e.key.toLowerCase() === "n" &&
    !e.target.closest("input,select,textarea,[contenteditable]")
  ) {
    e.preventDefault();
    loadPanel("new");
  }
});
panel.addEventListener("close", () => {
  generation++;
  clearTimeout(lookupTimer);
});
for (const dialog of [panel, confirmBox]) {
  dialog.onclick = (e) => {
    if (e.target !== dialog) return;
    const box = dialog.getBoundingClientRect();
    if (e.clientX < box.left || e.clientX > box.right || e.clientY < box.top || e.clientY > box.bottom)
      dialog.close();
  };
}
view.oninput = (e) => {
  if (e.target.matches(".range input")) {
    $(".range .error").textContent = "";
    return;
  }
  if (e.target.name !== "q") return;
  const target = route === "tickets" ? filters : directory;
  target.q = e.target.value;
  if (route === "tickets") filters.page = 1;
  clearTimeout(timer);
  version++;
  timer = setTimeout(() => refresh(), 240);
};
view.onchange = (e) => {
  if (!e.target.matches("select")) return;
  const target = route === "tickets" ? filters : directory;
  target[e.target.name] = e.target.value;
  if (route === "tickets") filters.page = 1;
  refresh();
};
view.onsubmit = (e) => {
  e.preventDefault();
  const values = Object.fromEntries(new FormData(e.target));
  if (values.from && values.to && values.from > values.to) {
    $(".range .error").textContent = "End date must be on or after start date.";
    return;
  }
  range = values;
  refresh();
};
async function download(button) {
  const form = $(".range");
  if (!form.reportValidity()) return;
  const dates = Object.fromEntries(new FormData(form));
  if (query(dates) !== query(range)) {
    $(".error", form).textContent = "Apply your date changes before exporting.";
    $(".primary", form).focus();
    return;
  }
  button.disabled = true;
  try {
    const res = await fetch("/api/reports.csv?" + query(range));
    if (!res.ok) throw Error();
    const a = document.createElement("a");
    a.href = URL.createObjectURL(await res.blob());
    a.download = "resolvedesk.csv";
    a.click();
    setTimeout(() => URL.revokeObjectURL(a.href), 5000);
  } catch {
    $(".range .error").textContent = "Export failed. Check the connection and try again.";
  } finally {
    button.disabled = false;
  }
}
document.addEventListener("click", (event) => {
  const button = event.target.closest("[data-act]");
  if (!button) return;
  const { act, id } = button.dataset;
  switch (act) {
    case "retry":
      refresh(true);
      break;
    case "queue": {
      attention = id === "urgent";
      const d = attention ? overviewData.urgent : overviewData.recent;
      $(".queue .tabs")
        .querySelectorAll("button")
        .forEach((n) => n.setAttribute("aria-pressed", n === button));
      $("#queue").innerHTML = d.items.length
        ? tickets(d.items)
        : empty(attention ? "No unresolved high or critical tickets" : "No tickets yet");
      icons();
      break;
    }
    case "all":
      goTickets(attention ? { urgent: true, sort: "priority" } : {});
      break;
    case "metric":
      goTickets({ status: id });
      break;
    case "new":
    case "ticket":
    case "editTicket":
    case "employee":
    case "editEmployee":
      loadPanel(act, id);
      break;
    case "employeePage":
      loadPanel("employee", editId, id);
      break;
    case "addEmployee":
      employeeForm();
      break;
    case "close":
      panel.close();
      break;
    case "delete":
      askDelete();
      break;
    case "cancelDelete":
      confirmBox.close();
      break;
    case "yesDelete":
      removeTicket(button);
      break;
    case "status":
      filters.status = id;
      filters.page = 1;
      refresh();
      break;
    case "unurgent":
      delete filters.urgent;
      filters.page = 1;
      refresh();
      break;
    case "clear":
      if (route === "tickets") filters = {};
      else directory = {};
      refresh();
      break;
    case "prev":
    case "next":
      filters.page = (filters.page || 1) + (act === "next" ? 1 : -1);
      refresh();
      break;
    case "csv":
      download(button);
      break;
    case "reset":
      range = {};
      refresh();
      break;
  }
});
window.onhashchange = navigate;
icons();
navigate();
