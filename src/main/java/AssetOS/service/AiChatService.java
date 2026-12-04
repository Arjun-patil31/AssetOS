package AssetOS.service;

import AssetOS.model.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class AiChatService {

    private final SampleDataService dataService;
    private final RestClient restClient;

    @Value("${assetos.ai.gemini.api-key:}")
    private String geminiApiKey;

    @Value("${assetos.ai.gemini.model:gemini-2.5-flash}")
    private String geminiModel;

    public AiChatService(SampleDataService dataService) {
        this.dataService = dataService;
        this.restClient = RestClient.create();
    }

    public Map<String, Object> chat(String userMessage, List<Map<String, String>> history, User currentUser) {
        String prompt = userMessage == null ? "" : userMessage.trim();
        if (prompt.isEmpty()) {
            return buildWelcomeResponse(currentUser);
        }

        if (geminiApiKey != null && !geminiApiKey.isBlank()) {
            String geminiReply = tryGeminiReply(prompt, history, currentUser);
            if (geminiReply != null && !geminiReply.isBlank()) {
                Map<String, Object> res = new LinkedHashMap<>();
                res.put("reply", geminiReply);
                res.put("mode", "Gemini AI (" + geminiModel + ")");
                res.put("geminiEnabled", true);
                res.put("suggestions", defaultSuggestions());
                res.put("links", detectRelevantLinks(prompt.toLowerCase()));
                return res;
            }
        }

        return generateSmartLocalReply(prompt, currentUser);
    }

    public boolean isGeminiConfigured() {
        return geminiApiKey != null && !geminiApiKey.isBlank();
    }

    private Map<String, Object> buildWelcomeResponse(User currentUser) {
        String name = (currentUser != null && currentUser.getFullName() != null) ? currentUser.getFullName() : "there";
        DashboardStats s = dataService.getDashboardStats();
        String reply = String.format(
                "Hello **%s**! I'm **AssetOS AI**, connected live to your inventory (%d assets, %d available, %d assigned, %d under maintenance).\n\nAsk me anything about assets, employees, maintenance tickets, warranties, expenses, vendors, or how to navigate AssetOS.",
                name, s.getTotalAssets(), s.getAvailableAssets(), s.getAssignedAssets(), s.getUnderMaintenance()
        );
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("reply", reply);
        res.put("mode", isGeminiConfigured() ? "Gemini AI" : "AssetOS Smart AI");
        res.put("geminiEnabled", isGeminiConfigured());
        res.put("suggestions", defaultSuggestions());
        res.put("links", List.of());
        return res;
    }

    @SuppressWarnings("unchecked")
    private String tryGeminiReply(String userMessage, List<Map<String, String>> history, User currentUser) {
        try {
            String url = "https://generativelanguage.googleapis.com/v1beta/models/" + geminiModel + ":generateContent?key=" + geminiApiKey.trim();

            String systemContext = buildLiveContextSnapshot(currentUser);
            List<Map<String, Object>> contents = new ArrayList<>();

            if (history != null) {
                int start = Math.max(0, history.size() - 6);
                for (int i = start; i < history.size(); i++) {
                    Map<String, String> turn = history.get(i);
                    if (turn == null) continue;
                    String role = "assistant".equalsIgnoreCase(turn.get("role")) ? "model" : "user";
                    String text = turn.get("text");
                    if (text != null && !text.isBlank()) {
                        contents.add(Map.of("role", role, "parts", List.of(Map.of("text", text))));
                    }
                }
            }
            contents.add(Map.of("role", "user", "parts", List.of(Map.of("text", userMessage))));

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("systemInstruction", Map.of("parts", List.of(Map.of("text", systemContext))));
            body.put("contents", contents);
            body.put("generationConfig", Map.of("temperature", 0.35, "maxOutputTokens", 512));

            Map<String, Object> response = restClient.post()
                    .uri(url)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(Map.class);

            if (response == null) return null;
            Object candidatesObj = response.get("candidates");
            if (!(candidatesObj instanceof List<?> candidates) || candidates.isEmpty()) return null;
            Object first = candidates.get(0);
            if (!(first instanceof Map<?, ?> firstMap)) return null;
            Object contentObj = firstMap.get("content");
            if (!(contentObj instanceof Map<?, ?> contentMap)) return null;
            Object partsObj = contentMap.get("parts");
            if (!(partsObj instanceof List<?> parts) || parts.isEmpty()) return null;
            Object p0 = parts.get(0);
            if (p0 instanceof Map<?, ?> pMap && pMap.get("text") != null) {
                return pMap.get("text").toString().trim();
            }
            return null;
        } catch (Exception ex) {
            return null;
        }
    }

    private String buildLiveContextSnapshot(User currentUser) {
        DashboardStats stats = dataService.getDashboardStats();
        List<Asset> assets = dataService.getAllAssets();
        List<MaintenanceRecord> maint = dataService.getAllMaintenanceRecords();
        List<Employee> employees = dataService.getAllEmployees();
        List<Expense> expenses = dataService.getAllExpenses();
        List<Vendor> vendors = dataService.getAllVendors();

        StringBuilder sb = new StringBuilder();
        sb.append("You are AssetOS AI, a concise, accurate IT Asset Management assistant inside AssetOS.\n");
        sb.append("Only state facts present in the live data below; do not invent asset tags or numbers. Use short bullet points and INR formatting when quoting values.\n");
        if (currentUser != null) {
            sb.append("Signed-in user: ").append(currentUser.getFullName()).append(" (").append(currentUser.getRole()).append(")\n");
        }
        sb.append(String.format("KPI Summary: Total=%d, Available=%d, Assigned=%d, UnderMaintenance=%d, Disposed=%d, PurchaseValue=%s, BookValue=%s, WarrantiesExpiringSoon=%d, Utilization=%.1f%%\n",
                stats.getTotalAssets(), stats.getAvailableAssets(), stats.getAssignedAssets(),
                stats.getUnderMaintenance(), stats.getDisposedAssets(),
                stats.getTotalPurchaseValue(), stats.getCurrentBookValue(),
                stats.getWarrantyExpiringSoon(), stats.getUtilizationRate()));

        sb.append("Assets: ");
        sb.append(assets.stream().limit(25).map(a ->
                a.getAssetTag() + "|" + a.getName() + "|" + a.getCategory() + "|" + a.getStatus()
                        + "|Holder:" + (a.getHolder() != null ? a.getHolder() : "Unassigned")
                        + "|Dept:" + (a.getDepartment() != null ? a.getDepartment() : "-")
                        + "|Warranty:" + (a.getWarrantyExpiry() != null ? a.getWarrantyExpiry() : "-")
        ).collect(Collectors.joining("; ")));
        sb.append("\nMaintenance: ");
        sb.append(maint.stream().limit(15).map(m ->
                m.getTicketId() + "|" + m.getAssetTag() + " " + m.getAssetName() + "|" + m.getStatus() + "|" + m.getPriority() + "|" + m.getIssueDescription()
        ).collect(Collectors.joining("; ")));
        sb.append("\nEmployees: ");
        sb.append(employees.stream().limit(20).map(e ->
                e.getEmployeeId() + "|" + e.getFullName() + "|" + e.getDepartment() + "|" + e.getJobTitle() + "|" + e.getStatus()
        ).collect(Collectors.joining("; ")));
        sb.append("\nVendors: ");
        sb.append(vendors.stream().limit(15).map(v ->
                v.getVendorCode() + "|" + v.getVendorName() + "|" + v.getCategory()
        ).collect(Collectors.joining("; ")));
        sb.append("\nExpenses: ");
        sb.append(expenses.stream().limit(12).map(ex ->
                ex.getExpenseNo() + "|" + ex.getCategory() + "|" + ex.getAmount() + "|" + ex.getPaidTo() + "|" + ex.getDate()
        ).collect(Collectors.joining("; ")));
        return sb.toString();
    }

    private Map<String, Object> generateSmartLocalReply(String prompt, User currentUser) {
        String q = prompt.toLowerCase(Locale.ROOT);
        DashboardStats stats = dataService.getDashboardStats();
        List<Asset> assets = dataService.getAllAssets();
        List<Employee> employees = dataService.getAllEmployees();
        List<Assignment> assignments = dataService.getAllAssignments();
        List<MaintenanceRecord> maint = dataService.getAllMaintenanceRecords();
        List<AssetReturn> returns = dataService.getAllReturns();
        List<AssetTransferRecord> transfers = dataService.getAllTransfers();
        List<AssetDisposal> disposals = dataService.getAllDisposals();
        List<Expense> expenses = dataService.getAllExpenses();
        List<Vendor> vendors = dataService.getAllVendors();

        String reply;
        List<String> suggestions = defaultSuggestions();
        List<Map<String, String>> links = detectRelevantLinks(q);

        // 1. Specific Asset Tag lookup (e.g., AST0009)
        Matcher tagMatch = Pattern.compile("\\b(ast\\d+)\\b", Pattern.CASE_INSENSITIVE).matcher(prompt);
        if (tagMatch.find()) {
            String tag = tagMatch.group(1).toUpperCase(Locale.ROOT);
            Asset found = dataService.getAssetByTag(tag);
            if (found != null) {
                reply = String.format(
                        "**%s — %s**\n• **Category / Brand:** %s (%s)\n• **Status:** %s (%s condition)\n• **Assigned To / Dept:** %s (%s)\n• **Location:** %s\n• **Purchase Cost / Book Value:** %s / %s\n• **Warranty Expiry:** %s",
                        found.getAssetTag(), found.getName(),
                        nonEmpty(found.getCategory()), nonEmpty(found.getBrand()),
                        nonEmpty(found.getStatus()), nonEmpty(found.getCondition()),
                        nonEmpty(found.getHolder()), nonEmpty(found.getDepartment()),
                        nonEmpty(found.getLocation()),
                        nonEmpty(found.getPurchaseCost()), nonEmpty(found.getBookValue()),
                        nonEmpty(found.getWarrantyExpiry())
                );
                links = List.of(link("Open Asset Entry", "/assets"), link("View Assignments", "/assignments"));
                return response(reply, suggestions, links);
            } else {
                reply = "I couldn't find an asset with tag **" + tag + "**. You can browse or add assets on the Asset Entry page.";
                links = List.of(link("Open Asset Entry", "/assets"));
                return response(reply, suggestions, links);
            }
        }

        // 2. Greetings / Help
        if (q.matches("^(hi|hello|hey|help|what can you do|commands).*")) {
            String who = currentUser != null ? currentUser.getFullName() : "User";
            reply = "Hi **" + who + "**! Here is what I can help you with right now:\n"
                    + "• **Inventory Overview:** *\"Give me an asset summary\"* or *\"How many laptops are available?\"*\n"
                    + "• **Asset Lookup:** *\"Check AST0009\"* or *\"Find MacBook assets\"*\n"
                    + "• **Maintenance & Warranties:** *\"Show open maintenance tickets\"* or *\"Expiring warranties\"*\n"
                    + "• **People & Operations:** *\"List IT employees\"*, *\"Recent assignments\"*, *\"Vendor list\"*, or *\"Total expenses\"*";
            return response(reply, suggestions, links);
        }

        // 3. Maintenance & Repairs
        if (containsAny(q, "mainten", "repair", "ticket", "broken", "issue", "fix", "service")) {
            List<MaintenanceRecord> openTickets = maint.stream()
                    .filter(m -> !"Resolved".equalsIgnoreCase(m.getStatus()) && !"Closed".equalsIgnoreCase(m.getStatus()))
                    .toList();
            StringBuilder sb = new StringBuilder();
            sb.append(String.format("**Maintenance Summary:** %d total tickets (%d active/open, %d asset(s) currently Under Maintenance).\n\n",
                    maint.size(), openTickets.size(), stats.getUnderMaintenance()));
            for (MaintenanceRecord m : (openTickets.isEmpty() ? maint : openTickets).stream().limit(5).toList()) {
                sb.append(String.format("• **%s** (%s — %s): %s • *%s* (%s priority)\n",
                        m.getTicketId(), m.getAssetTag(), m.getAssetName(), m.getIssueDescription(), m.getStatus(), m.getPriority()));
            }
            reply = sb.toString().trim();
            links = List.of(link("Go to Maintenance", "/maintenance"));
            suggestions = List.of("Available assets", "Expiring warranties", "Total expenses");
            return response(reply, suggestions, links);
        }

        // 4. Warranties
        if (containsAny(q, "warrant", "expir", "renew")) {
            List<Asset> withWarranty = assets.stream()
                    .filter(a -> a.getWarrantyExpiry() != null && !a.getWarrantyExpiry().isBlank() && !"N/A".equalsIgnoreCase(a.getWarrantyExpiry()))
                    .limit(6)
                    .toList();
            StringBuilder sb = new StringBuilder();
            sb.append(String.format("**Warranty Overview:** **%d** warranties expiring soon across the inventory.\n\n", stats.getWarrantyExpiringSoon()));
            for (Asset a : withWarranty) {
                sb.append(String.format("• **%s** (%s) — Expires: **%s** • Status: %s\n",
                        a.getAssetTag(), a.getName(), a.getWarrantyExpiry(), a.getStatus()));
            }
            reply = sb.toString().trim();
            links = List.of(link("View Assets", "/assets"), link("Reports & Audit", "/reports"));
            return response(reply, suggestions, links);
        }

        // 5. Expenses & Budget / Value / Depreciation
        if (containsAny(q, "expense", "spend", "cost", "budget", "value", "depreciat", "price", "money", "inr", "₹")) {
            long totalExp = 0;
            for (Expense e : expenses) {
                totalExp += parseCurrency(e.getAmount());
            }
            StringBuilder sb = new StringBuilder();
            sb.append(String.format("**Financial & Expense Summary:**\n• **Total Purchase Value:** %s\n• **Current Book Value:** %s\n• **Logged Expenses (%d entries):** ₹%s\n\nRecent expenses:\n",
                    stats.getTotalPurchaseValue(), stats.getCurrentBookValue(), expenses.size(), formatIndianNumber(totalExp)));
            for (Expense e : expenses.stream().limit(4).toList()) {
                sb.append(String.format("• **%s** (%s) — **%s** to %s (%s)\n",
                        e.getExpenseNo(), e.getCategory(), e.getAmount(), e.getPaidTo(), e.getDate()));
            }
            reply = sb.toString().trim();
            links = List.of(link("Open Expenses", "/expenses"), link("Financial Reports", "/reports"));
            return response(reply, suggestions, links);
        }

        // 6. Vendors
        if (containsAny(q, "vendor", "supplier", "dealer", "seller")) {
            StringBuilder sb = new StringBuilder();
            sb.append(String.format("**Vendors Directory (%d registered):**\n\n", vendors.size()));
            for (Vendor v : vendors.stream().limit(6).toList()) {
                sb.append(String.format("• **%s** (`%s`) — Contact: %s (%s)\n",
                        v.getVendorName(), v.getVendorCode(), nonEmpty(v.getContactPerson()), nonEmpty(v.getCategory())));
            }
            reply = sb.toString().trim();
            links = List.of(link("Open Vendors", "/vendors"));
            return response(reply, suggestions, links);
        }

        // 7. Employees / Staff / Departments
        if (containsAny(q, "employ", "staff", "team", "people", "who has", "department", "dept")) {
            String deptFilter = detectDepartment(q);
            List<Employee> filtered = deptFilter != null
                    ? employees.stream().filter(e -> deptFilter.equalsIgnoreCase(e.getDepartment())).toList()
                    : employees;
            StringBuilder sb = new StringBuilder();
            sb.append(deptFilter != null
                    ? String.format("**Employees in %s (%d found):**\n\n", deptFilter, filtered.size())
                    : String.format("**Employees Overview (%d total):**\n\n", employees.size()));
            for (Employee e : filtered.stream().limit(6).toList()) {
                sb.append(String.format("• **%s** (%s) — %s, %s • %s\n",
                        e.getFullName(), e.getEmployeeId(), nonEmpty(e.getJobTitle()), nonEmpty(e.getDepartment()), nonEmpty(e.getStatus())));
            }
            reply = sb.toString().trim();
            links = List.of(link("Open Employees", "/employees"), link("View Assignments", "/assignments"));
            return response(reply, suggestions, links);
        }

        // 8. Assignments / Returns / Transfers / Disposals
        if (containsAny(q, "assign", "return", "transfer", "dispos", "retir")) {
            StringBuilder sb = new StringBuilder();
            sb.append(String.format("**Lifecycle Activity:** %d Assignments • %d Returns • %d Transfers • %d Disposals.\n\n",
                    assignments.size(), returns.size(), transfers.size(), disposals.size()));
            if (q.contains("return")) {
                sb.append("Recent Returns:\n");
                returns.stream().limit(4).forEach(r -> sb.append(String.format("• **%s** — %s (%s) returned on %s\n",
                        r.getReturnNo(), r.getAssetName(), r.getReturnedBy(), r.getDate())));
                links = List.of(link("Asset Return", "/asset-return"));
            } else if (q.contains("transfer")) {
                sb.append("Recent Transfers:\n");
                transfers.stream().limit(4).forEach(t -> sb.append(String.format("• **%s** — %s moved to %s (%s)\n",
                        t.getTransferNo(), t.getAssetName(), t.getToEmployee(), t.getDate())));
                links = List.of(link("Asset Transfer", "/asset-transfer"));
            } else if (containsAny(q, "dispos", "retir")) {
                sb.append("Recent Disposals:\n");
                disposals.stream().limit(4).forEach(d -> sb.append(String.format("• **%s** — %s (%s) on %s\n",
                        d.getDisposalNo(), d.getAssetName(), d.getMethod(), d.getDate())));
                links = List.of(link("Asset Disposal", "/asset-disposal"));
            } else {
                sb.append("Recent Assignments:\n");
                assignments.stream().limit(5).forEach(a -> sb.append(String.format("• **%s** — %s assigned to **%s** (%s) on %s\n",
                        a.getAssignmentId(), a.getAssetName(), a.getEmployeeName(), a.getDepartment(), a.getAssignedDate())));
                links = List.of(link("Open Assignments", "/assignments"));
            }
            reply = sb.toString().trim();
            return response(reply, suggestions, links);
        }

        // 9. Specific Asset Search by status, category, or keyword (laptop, available, macbook, dell, hp, printer, desktop, etc.)
        List<Asset> matchedAssets = filterAssetsByQuery(q, assets);
        if (!matchedAssets.isEmpty() && !containsAny(q, "summary", "overview", "dashboard", "total", "report", "how many")) {
            StringBuilder sb = new StringBuilder();
            sb.append(String.format("**Found %d matching asset(s):**\n\n", matchedAssets.size()));
            for (Asset a : matchedAssets.stream().limit(6).toList()) {
                sb.append(String.format("• **%s** — %s (%s) • **%s** • Holder: %s\n",
                        a.getAssetTag(), a.getName(), nonEmpty(a.getCategory()), a.getStatus(), nonEmpty(a.getHolder())));
            }
            if (matchedAssets.size() > 6) {
                sb.append("\n...and ").append(matchedAssets.size() - 6).append(" more on the Asset Entry page.");
            }
            reply = sb.toString().trim();
            links = List.of(link("Open Asset Entry", "/assets"));
            return response(reply, suggestions, links);
        }

        // 10. Overall Summary / KPI fallback + smart keyword match
        if (containsAny(q, "summary", "overview", "status", "total", "count", "how many", "inventory", "dashboard", "asset")) {
            reply = String.format(
                    "**AssetOS Live Inventory Overview:**\n"
                            + "• **Total Assets:** %d (Utilization: %.1f%%)\n"
                            + "• **Available:** %d ready to assign\n"
                            + "• **Assigned:** %d currently in use\n"
                            + "• **Under Maintenance:** %d active repair items\n"
                            + "• **Disposed:** %d logged disposals\n"
                            + "• **Purchase / Book Value:** %s / %s\n"
                            + "• **Expiring Warranties:** %d",
                    stats.getTotalAssets(), stats.getUtilizationRate(),
                    stats.getAvailableAssets(), stats.getAssignedAssets(),
                    stats.getUnderMaintenance(), stats.getDisposedAssets(),
                    stats.getTotalPurchaseValue(), stats.getCurrentBookValue(),
                    stats.getWarrantyExpiringSoon()
            );
            links = List.of(link("View All Assets", "/assets"), link("Reports & Analytics", "/reports"));
            return response(reply, suggestions, links);
        }

        // 11. Export / Excel / PDF / Settings help
        if (containsAny(q, "export", "excel", "pdf", "import", "setting", "theme", "dark", "password", "sign out", "login")) {
            reply = "**Quick How-To Guide:**\n"
                    + "• **Export Excel / PDF:** Open any table page (Assets, Assignments, Employees, Expenses, Reports) and click the green **Excel** or **PDF** button.\n"
                    + "• **Bulk Import:** On **Asset Entry** or **Employee**, click **Import Excel** to download a template and upload `.xlsx`/`.csv` rows.\n"
                    + "• **Theme / Dark Mode / Settings:** Toggle dark mode via the moon icon in the top bar or configure preferences in **Settings**.\n"
                    + "• **Switch Account / Sign Out:** Click your profile pill at the top-right.";
            links = List.of(link("System Settings", "/settings"), link("Reports", "/reports"));
            return response(reply, suggestions, links);
        }

        // General helpful fallback
        reply = String.format(
                "I'm **AssetOS AI**. Right now there are **%d total assets** (%d available, %d assigned, %d under maintenance) and **%d employees**.\n\nTry asking about a specific asset tag (e.g. `AST0009`), **available laptops**, **open maintenance tickets**, **expiring warranties**, **vendors**, or **expenses**.",
                stats.getTotalAssets(), stats.getAvailableAssets(), stats.getAssignedAssets(), stats.getUnderMaintenance(), employees.size()
        );
        return response(reply, suggestions, links);
    }

    private List<Asset> filterAssetsByQuery(String q, List<Asset> assets) {
        String statusWanted = null;
        if (q.contains("available") || q.contains("ready")) statusWanted = "Available";
        else if (q.contains("assigned") || q.contains("in use")) statusWanted = "Assigned";
        else if (q.contains("maintenance") || q.contains("repair")) statusWanted = "Under Maintenance";
        else if (q.contains("retired") || q.contains("disposed")) statusWanted = "Retired";

        String[] keywords = q.replaceAll("[^a-z0-9\\s]", " ").trim().split("\\s+");
        Set<String> meaningful = Arrays.stream(keywords)
                .filter(w -> w.length() >= 2 && !STOP_WORDS.contains(w))
                .collect(Collectors.toSet());

        List<Asset> result = new ArrayList<>();
        for (Asset a : assets) {
            if (statusWanted != null && !statusWanted.equalsIgnoreCase(a.getStatus())) {
                continue;
            }
            if (statusWanted != null && meaningful.isEmpty()) {
                result.add(a);
                continue;
            }
            String hay = (nonEmpty(a.getAssetTag()) + " " + nonEmpty(a.getName()) + " " + nonEmpty(a.getCategory())
                    + " " + nonEmpty(a.getBrand()) + " " + nonEmpty(a.getHolder()) + " " + nonEmpty(a.getDepartment())
                    + " " + nonEmpty(a.getLocation())).toLowerCase(Locale.ROOT);
            for (String kw : meaningful) {
                if (hay.contains(kw) || (kw.endsWith("s") && kw.length() > 3 && hay.contains(kw.substring(0, kw.length() - 1)))) {
                    result.add(a);
                    break;
                }
            }
        }
        return result;
    }

    private String detectDepartment(String q) {
        for (String d : List.of("IT", "Operations", "Finance", "HR", "Sales", "Marketing")) {
            if (q.contains(d.toLowerCase(Locale.ROOT))) return d;
        }
        return null;
    }

    private Map<String, Object> response(String reply, List<String> suggestions, List<Map<String, String>> links) {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("reply", reply);
        res.put("mode", isGeminiConfigured() ? "AssetOS Smart AI (Gemini Ready)" : "AssetOS Smart AI");
        res.put("geminiEnabled", isGeminiConfigured());
        res.put("suggestions", suggestions);
        res.put("links", links);
        return res;
    }

    private List<String> defaultSuggestions() {
        return List.of("Asset summary", "Available laptops", "Open maintenance tickets", "Expiring warranties", "Recent expenses");
    }

    private List<Map<String, String>> detectRelevantLinks(String q) {
        List<Map<String, String>> links = new ArrayList<>();
        if (containsAny(q, "asset", "laptop", "desktop", "available")) links.add(link("Asset Entry", "/assets"));
        if (containsAny(q, "assign")) links.add(link("Assignments", "/assignments"));
        if (containsAny(q, "mainten", "repair", "ticket")) links.add(link("Maintenance", "/maintenance"));
        if (containsAny(q, "employ", "staff")) links.add(link("Employees", "/employees"));
        if (containsAny(q, "vendor")) links.add(link("Vendors", "/vendors"));
        if (containsAny(q, "expense", "cost", "budget")) links.add(link("Expenses", "/expenses"));
        if (containsAny(q, "report", "audit", "depreciat")) links.add(link("Reports", "/reports"));
        return links.stream().limit(2).toList();
    }

    private Map<String, String> link(String label, String href) {
        return Map.of("label", label, "href", href);
    }

    private boolean containsAny(String q, String... terms) {
        for (String t : terms) {
            if (q.contains(t)) return true;
        }
        return false;
    }

    private String nonEmpty(String s) {
        return (s != null && !s.isBlank()) ? s : "-";
    }

    private long parseCurrency(String val) {
        if (val == null || val.isBlank()) return 0;
        String digits = val.replaceAll("[^0-9]", "");
        if (digits.isEmpty()) return 0;
        try { return Long.parseLong(digits); } catch (NumberFormatException e) { return 0; }
    }

    private String formatIndianNumber(long amount) {
        String s = String.valueOf(amount);
        if (s.length() <= 3) return s;
        String last3 = s.substring(s.length() - 3);
        String rest = s.substring(0, s.length() - 3);
        StringBuilder sb = new StringBuilder();
        while (rest.length() > 2) {
            sb.insert(0, "," + rest.substring(rest.length() - 2));
            rest = rest.substring(0, rest.length() - 2);
        }
        sb.insert(0, rest);
        return sb + "," + last3;
    }

    private static final Set<String> STOP_WORDS = Set.of(
            "show", "me", "all", "the", "are", "is", "any", "available", "assigned", "maintenance",
            "retired", "disposed", "list", "find", "get", "what", "which", "assets", "asset",
            "in", "for", "with", "how", "many", "status", "check", "tell", "about", "currently"
    );
}
