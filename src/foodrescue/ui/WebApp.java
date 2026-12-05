package foodrescue.ui;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import foodrescue.exception.FoodRescueException;
import foodrescue.model.BakeryFood;
import foodrescue.model.CookedFood;
import foodrescue.model.Distribution;
import foodrescue.model.Donation;
import foodrescue.model.Donor;
import foodrescue.model.FamilyRecipient;
import foodrescue.model.FoodItem;
import foodrescue.model.FreshProduce;
import foodrescue.model.Hotel;
import foodrescue.model.InstitutionRecipient;
import foodrescue.model.InstitutionType;
import foodrescue.model.PackagedFood;
import foodrescue.model.Recipient;
import foodrescue.model.Restaurant;
import foodrescue.model.Supermarket;
import foodrescue.service.AdjustableClock;
import foodrescue.service.DataStore;
import foodrescue.service.FoodRescueService;
import foodrescue.service.Report;
import foodrescue.storage.FileStorage;
import foodrescue.strategy.Allocation;
import foodrescue.strategy.DistributionStrategy;
import foodrescue.strategy.FairShareStrategy;
import foodrescue.strategy.UrgencyPriorityStrategy;
import java.awt.Desktop;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

/**
 * Antarmuka Web UI/UX modern untuk Smart Food Rescue and Distribution System.
 * Menggunakan HttpServer bawaan Java 17+ tanpa dependensi eksternal.
 */
public class WebApp {
    private static final String DATA_FILE = "data/foodrescue.dat";
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final FileStorage storage = new FileStorage(Paths.get(DATA_FILE));
    private final AdjustableClock clock = new AdjustableClock(Clock.systemDefaultZone());
    private final FoodRescueService service;
    private final List<DistributionStrategy> strategies = List.of(
            new UrgencyPriorityStrategy(),
            new FairShareStrategy()
    );
    private final Path webRoot;

    public WebApp() {
        DataStore store;
        try {
            store = storage.load();
        } catch (FoodRescueException e) {
            System.out.println("! " + e.getMessage() + " -> memulai dengan data kosong.");
            store = new DataStore();
        }
        this.service = new FoodRescueService(store, clock);
        this.webRoot = resolveWebRoot();
    }

    private Path resolveWebRoot() {
        Path direct = Paths.get("web");
        if (Files.isDirectory(direct)) return direct;
        Path parent = Paths.get("../web");
        if (Files.isDirectory(parent)) return parent;
        return direct;
    }

    public static void main(String[] args) throws IOException {
        int port = 8080;
        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException ignored) { }
        }
        new WebApp().start(port);
    }

    public void start(int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.setExecutor(Executors.newFixedThreadPool(4));

        server.createContext("/api/state", this::handleGetState);
        server.createContext("/api/donors", this::handleAddDonor);
        server.createContext("/api/recipients", this::handleAddRecipient);
        server.createContext("/api/donations", this::handleRecordDonation);
        server.createContext("/api/distributions/preview", this::handlePreviewDistribution);
        server.createContext("/api/distributions/execute", this::handleExecuteDistribution);
        server.createContext("/api/distributions/confirm", this::handleConfirmDistribution);
        server.createContext("/api/distributions/cancel", this::handleCancelDistribution);
        server.createContext("/api/clock/advance", this::handleAdvanceClock);
        server.createContext("/api/stock/expire", this::handleExpireStock);
        server.createContext("/api/demo", this::handleLoadDemo);
        server.createContext("/api/save", this::handleSave);
        server.createContext("/", this::handleStatic);

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                storage.save(service.getStore());
            } catch (Exception ignored) { }
        }));

        server.start();
        String url = "http://localhost:" + port;
        System.out.println("=====================================================");
        System.out.println("  SMART FOOD RESCUE WEB UI BERJALAN DI:");
        System.out.println("  " + url);
        System.out.println("  Tekan Ctrl+C untuk berhenti & menyimpan data.");
        System.out.println("=====================================================");
        openBrowser(url);
    }

    private void openBrowser(String url) {
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(URI.create(url));
            }
        } catch (Exception ignored) { }
    }

    // ------------------------------------------------------------------ API Handlers

    private synchronized void handleGetState(HttpExchange ex) throws IOException {
        if (!requireMethod(ex, "GET")) return;
        sendJson(ex, 200, buildStateJson());
    }

    private synchronized void handleAddDonor(HttpExchange ex) throws IOException {
        if (!requireMethod(ex, "POST")) return;
        try {
            Map<String, Object> body = JsonUtil.parseObject(readBody(ex));
            String type = str(body, "type");
            String name = str(body, "name");
            String address = str(body, "address");
            String contact = str(body, "contact");
            String id = service.nextId("DNR");
            Donor donor;
            switch (type) {
                case "RESTAURANT":
                    donor = new Restaurant(id, name, address, contact, str(body, "cuisine"));
                    break;
                case "HOTEL":
                    donor = new Hotel(id, name, address, contact, num(body, "stars", 3));
                    break;
                case "SUPERMARKET":
                    donor = new Supermarket(id, name, address, contact, str(body, "branch"));
                    break;
                default:
                    throw new FoodRescueException("Jenis donatur tidak valid.") { };
            }
            service.addDonor(donor);
            storage.save(service.getStore());
            sendJson(ex, 200, "{\"ok\":true,\"message\":\"Donatur berhasil didaftarkan.\",\"state\":" + buildStateJson() + "}");
        } catch (FoodRescueException e) {
            sendError(ex, 400, e.getMessage());
        } catch (Exception e) {
            sendError(ex, 400, "Format data tidak valid: " + e.getMessage());
        }
    }

    private synchronized void handleAddRecipient(HttpExchange ex) throws IOException {
        if (!requireMethod(ex, "POST")) return;
        try {
            Map<String, Object> body = JsonUtil.parseObject(readBody(ex));
            String type = str(body, "type");
            String name = str(body, "name");
            String address = str(body, "address");
            int needLevel = num(body, "needLevel", 3);
            boolean coldStorage = bool(body, "coldStorage");
            String id = service.nextId("RCP");
            Recipient recipient;
            if ("FAMILY".equals(type)) {
                recipient = new FamilyRecipient(
                        id, name, address, needLevel, coldStorage,
                        num(body, "members", 1),
                        bool(body, "hasToddler"),
                        bool(body, "hasElderly")
                );
            } else if ("INSTITUTION".equals(type)) {
                InstitutionType instType = InstitutionType.valueOf(str(body, "institutionType"));
                recipient = new InstitutionRecipient(
                        id, name, address, needLevel, coldStorage,
                        instType,
                        num(body, "beneficiaries", 10)
                );
            } else {
                throw new FoodRescueException("Jenis penerima tidak valid.") { };
            }
            service.addRecipient(recipient);
            storage.save(service.getStore());
            sendJson(ex, 200, "{\"ok\":true,\"message\":\"Penerima berhasil didaftarkan.\",\"state\":" + buildStateJson() + "}");
        } catch (FoodRescueException e) {
            sendError(ex, 400, e.getMessage());
        } catch (Exception e) {
            sendError(ex, 400, "Format data tidak valid: " + e.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    private synchronized void handleRecordDonation(HttpExchange ex) throws IOException {
        if (!requireMethod(ex, "POST")) return;
        try {
            Map<String, Object> body = JsonUtil.parseObject(readBody(ex));
            String donorId = str(body, "donorId");
            Donor donor = service.findDonor(donorId);
            Object rawItems = body.get("items");
            if (!(rawItems instanceof List)) {
                sendError(ex, 400, "Daftar item makanan wajib diisi.");
                return;
            }
            List<Object> itemsList = (List<Object>) rawItems;
            List<FoodItem> items = new ArrayList<>();
            LocalDateTime now = service.now();
            for (Object o : itemsList) {
                Map<String, Object> m = (Map<String, Object>) o;
                String cat = str(m, "category");
                String name = str(m, "name");
                int portions = num(m, "portions", 0);
                int hours = num(m, "hoursUntilDeadline", 0);
                LocalDateTime deadline = now.plusHours(hours);
                String id = service.nextId("FD");
                switch (cat) {
                    case "COOKED":
                        items.add(new CookedFood(id, name, portions, deadline, donor));
                        break;
                    case "BAKERY":
                        items.add(new BakeryFood(id, name, portions, deadline, donor));
                        break;
                    case "PACKAGED":
                        items.add(new PackagedFood(id, name, portions, deadline, donor, bool(m, "chilled")));
                        break;
                    case "FRESH":
                        items.add(new FreshProduce(id, name, portions, deadline, donor));
                        break;
                    default:
                        sendError(ex, 400, "Kategori makanan tidak dikenal: " + cat);
                        return;
                }
            }
            Donation donation = service.recordDonation(donorId, items);
            storage.save(service.getStore());
            sendJson(ex, 200, "{\"ok\":true,\"message\":\"Donasi " + JsonUtil.esc(donation.getId()) + " berhasil dicatat.\",\"state\":" + buildStateJson() + "}");
        } catch (FoodRescueException e) {
            sendError(ex, 400, e.getMessage());
        } catch (Exception e) {
            sendError(ex, 400, "Format donasi tidak valid: " + e.getMessage());
        }
    }

    private synchronized void handlePreviewDistribution(HttpExchange ex) throws IOException {
        if (!requireMethod(ex, "POST")) return;
        try {
            Map<String, Object> body = JsonUtil.parseObject(readBody(ex));
            int idx = num(body, "strategyIndex", 0);
            if (idx < 0 || idx >= strategies.size()) {
                sendError(ex, 400, "Strategi tidak valid.");
                return;
            }
            DistributionStrategy strategy = strategies.get(idx);
            List<Allocation> plan = service.createPlan(strategy);
            StringBuilder sb = new StringBuilder();
            sb.append("{\"ok\":true,\"strategyName\":").append(JsonUtil.q(strategy.getName())).append(",\"allocations\":[");
            for (int i = 0; i < plan.size(); i++) {
                Allocation a = plan.get(i);
                if (i > 0) sb.append(',');
                sb.append('{')
                        .append("\"recipientId\":").append(JsonUtil.q(a.getRecipient().getId())).append(',')
                        .append("\"recipientName\":").append(JsonUtil.q(a.getRecipient().getName())).append(',')
                        .append("\"recipientType\":").append(JsonUtil.q(a.getRecipient().getTypeLabel())).append(',')
                        .append("\"priority\":").append(a.getRecipient().calculatePriority()).append(',')
                        .append("\"itemId\":").append(JsonUtil.q(a.getItem().getId())).append(',')
                        .append("\"itemName\":").append(JsonUtil.q(a.getItem().getName())).append(',')
                        .append("\"category\":").append(JsonUtil.q(a.getItem().getCategory().getLabel())).append(',')
                        .append("\"portions\":").append(a.getPortions()).append(',')
                        .append("\"urgency\":").append(JsonUtil.q(a.getItem().getUrgencyLabel(service.now())))
                        .append('}');
            }
            sb.append("],\"state\":").append(buildStateJson()).append('}');
            sendJson(ex, 200, sb.toString());
        } catch (FoodRescueException e) {
            sendError(ex, 400, e.getMessage());
        }
    }

    private synchronized void handleExecuteDistribution(HttpExchange ex) throws IOException {
        if (!requireMethod(ex, "POST")) return;
        try {
            Map<String, Object> body = JsonUtil.parseObject(readBody(ex));
            int idx = num(body, "strategyIndex", 0);
            if (idx < 0 || idx >= strategies.size()) {
                sendError(ex, 400, "Strategi tidak valid.");
                return;
            }
            DistributionStrategy strategy = strategies.get(idx);
            List<Allocation> plan = service.createPlan(strategy);
            if (plan.isEmpty()) {
                sendError(ex, 400, "Tidak ada alokasi yang dapat dibuat (stok habis / kebutuhan terpenuhi / tidak cocok).");
                return;
            }
            List<Distribution> created = service.executePlan(plan);
            storage.save(service.getStore());
            sendJson(ex, 200, "{\"ok\":true,\"message\":\"" + created.size() + " distribusi berhasil dibuat.\",\"state\":" + buildStateJson() + "}");
        } catch (FoodRescueException e) {
            sendError(ex, 400, e.getMessage());
        }
    }

    private synchronized void handleConfirmDistribution(HttpExchange ex) throws IOException {
        if (!requireMethod(ex, "POST")) return;
        try {
            Map<String, Object> body = JsonUtil.parseObject(readBody(ex));
            Distribution d = service.confirmDelivery(str(body, "id"));
            storage.save(service.getStore());
            sendJson(ex, 200, "{\"ok\":true,\"message\":\"Pengiriman " + JsonUtil.esc(d.getId()) + " dikonfirmasi terkirim.\",\"state\":" + buildStateJson() + "}");
        } catch (FoodRescueException e) {
            sendError(ex, 400, e.getMessage());
        }
    }

    private synchronized void handleCancelDistribution(HttpExchange ex) throws IOException {
        if (!requireMethod(ex, "POST")) return;
        try {
            Map<String, Object> body = JsonUtil.parseObject(readBody(ex));
            Distribution d = service.cancelDistribution(str(body, "id"));
            storage.save(service.getStore());
            sendJson(ex, 200, "{\"ok\":true,\"message\":\"Distribusi " + JsonUtil.esc(d.getId()) + " dibatalkan.\",\"state\":" + buildStateJson() + "}");
        } catch (FoodRescueException e) {
            sendError(ex, 400, e.getMessage());
        }
    }

    private synchronized void handleAdvanceClock(HttpExchange ex) throws IOException {
        if (!requireMethod(ex, "POST")) return;
        try {
            Map<String, Object> body = JsonUtil.parseObject(readBody(ex));
            int hours = num(body, "hours", 1);
            if (hours <= 0 || hours > 24 * 30) {
                sendError(ex, 400, "Jam harus antara 1 sampai 720.");
                return;
            }
            clock.advance(Duration.ofHours(hours));
            sendJson(ex, 200, "{\"ok\":true,\"message\":\"Waktu simulasi dimajukan +" + hours + " jam.\",\"state\":" + buildStateJson() + "}");
        } catch (Exception e) {
            sendError(ex, 400, "Input jam tidak valid.");
        }
    }

    private synchronized void handleExpireStock(HttpExchange ex) throws IOException {
        if (!requireMethod(ex, "POST")) return;
        int wasted = service.expireOutdatedItems();
        storage.save(service.getStore());
        String msg = wasted == 0
                ? "Tidak ada makanan baru yang kedaluwarsa."
                : wasted + " porsi ditandai sebagai terbuang karena tidak layak lagi.";
        sendJson(ex, 200, "{\"ok\":true,\"message\":" + JsonUtil.q(msg) + ",\"state\":" + buildStateJson() + "}");
    }

    private synchronized void handleLoadDemo(HttpExchange ex) throws IOException {
        if (!requireMethod(ex, "POST")) return;
        DemoData.load(service);
        storage.save(service.getStore());
        sendJson(ex, 200, "{\"ok\":true,\"message\":\"Data demo berhasil dimuat!\",\"state\":" + buildStateJson() + "}");
    }

    private synchronized void handleSave(HttpExchange ex) throws IOException {
        if (!requireMethod(ex, "POST")) return;
        storage.save(service.getStore());
        sendJson(ex, 200, "{\"ok\":true,\"message\":\"Data tersimpan di " + DATA_FILE + "\",\"state\":" + buildStateJson() + "}");
    }

    // ------------------------------------------------------------------ Static Files

    private void handleStatic(HttpExchange ex) throws IOException {
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) {
            sendError(ex, 405, "Method Not Allowed");
            return;
        }
        String rawPath = ex.getRequestURI().getPath();
        if (rawPath == null || rawPath.equals("/") || rawPath.isEmpty()) {
            rawPath = "/index.html";
        }
        String clean = rawPath.replace("..", "");
        Path target = webRoot.resolve(clean.substring(1)).normalize();
        if (!target.startsWith(webRoot.normalize()) || !Files.exists(target) || Files.isDirectory(target)) {
            byte[] notFound = "404 Not Found".getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(404, notFound.length);
            try (OutputStream os = ex.getResponseBody()) {
                os.write(notFound);
            }
            return;
        }
        byte[] bytes = Files.readAllBytes(target);
        ex.getResponseHeaders().set("Content-Type", contentType(target.toString()));
        ex.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static String contentType(String path) {
        if (path.endsWith(".html")) return "text/html; charset=utf-8";
        if (path.endsWith(".css")) return "text/css; charset=utf-8";
        if (path.endsWith(".js")) return "application/javascript; charset=utf-8";
        if (path.endsWith(".svg")) return "image/svg+xml";
        if (path.endsWith(".png")) return "image/png";
        return "application/octet-stream";
    }

    // ------------------------------------------------------------------ State Serialization

    private String buildStateJson() {
        LocalDateTime now = service.now();
        Report r = service.generateReport();
        StringBuilder sb = new StringBuilder();
        sb.append('{');
        sb.append("\"now\":").append(JsonUtil.q(now.format(FMT))).append(',');

        // Report
        sb.append("\"report\":{")
                .append("\"donors\":").append(r.getDonors()).append(',')
                .append("\"recipients\":").append(r.getRecipients()).append(',')
                .append("\"donatedPortions\":").append(r.getDonatedPortions()).append(',')
                .append("\"deliveredPortions\":").append(r.getDeliveredPortions()).append(',')
                .append("\"plannedPortions\":").append(r.getPlannedPortions()).append(',')
                .append("\"wastedPortions\":").append(r.getWastedPortions()).append(',')
                .append("\"remainingPortions\":").append(r.getRemainingPortions()).append(',')
                .append("\"rescueRate\":").append(String.format(java.util.Locale.US, "%.1f", r.getRescueRate())).append(',')
                .append("\"wasteRate\":").append(String.format(java.util.Locale.US, "%.1f", r.getWasteRate()))
                .append("},");

        // Donors
        List<Donor> donors = service.getDonors();
        sb.append("\"donors\":[");
        for (int i = 0; i < donors.size(); i++) {
            Donor d = donors.get(i);
            if (i > 0) sb.append(',');
            sb.append('{')
                    .append("\"id\":").append(JsonUtil.q(d.getId())).append(',')
                    .append("\"name\":").append(JsonUtil.q(d.getName())).append(',')
                    .append("\"type\":").append(JsonUtil.q(d.getDonorType())).append(',')
                    .append("\"detail\":").append(JsonUtil.q(d.getDetail())).append(',')
                    .append("\"address\":").append(JsonUtil.q(d.getAddress())).append(',')
                    .append("\"contact\":").append(JsonUtil.q(d.getContact()))
                    .append('}');
        }
        sb.append("],");

        // Recipients
        List<Recipient> recipients = service.getRecipients();
        sb.append("\"recipients\":[");
        for (int i = 0; i < recipients.size(); i++) {
            Recipient rec = recipients.get(i);
            if (i > 0) sb.append(',');
            sb.append('{')
                    .append("\"id\":").append(JsonUtil.q(rec.getId())).append(',')
                    .append("\"name\":").append(JsonUtil.q(rec.getName())).append(',')
                    .append("\"typeLabel\":").append(JsonUtil.q(rec.getTypeLabel())).append(',')
                    .append("\"address\":").append(JsonUtil.q(rec.getAddress())).append(',')
                    .append("\"needLevel\":").append(rec.getNeedLevel()).append(',')
                    .append("\"coldStorage\":").append(rec.hasColdStorage()).append(',')
                    .append("\"dailyDemand\":").append(rec.getDailyDemand()).append(',')
                    .append("\"receivedToday\":").append(service.receivedToday(rec)).append(',')
                    .append("\"priority\":").append(rec.calculatePriority())
                    .append('}');
        }
        sb.append("],");

        // Available Stock
        List<FoodItem> stock = service.getAvailableStock();
        sb.append("\"stock\":[");
        for (int i = 0; i < stock.size(); i++) {
            if (i > 0) sb.append(',');
            appendFoodItem(sb, stock.get(i), now);
        }
        sb.append("],");

        // Donations & All Items
        List<Donation> donations = service.getDonations();
        sb.append("\"donations\":[");
        for (int i = 0; i < donations.size(); i++) {
            Donation don = donations.get(i);
            if (i > 0) sb.append(',');
            sb.append('{')
                    .append("\"id\":").append(JsonUtil.q(don.getId())).append(',')
                    .append("\"donorName\":").append(JsonUtil.q(don.getDonor().getName())).append(',')
                    .append("\"donatedAt\":").append(JsonUtil.q(don.getDonatedAt().format(FMT))).append(',')
                    .append("\"totalPortions\":").append(don.getTotalPortions()).append(',')
                    .append("\"itemsCount\":").append(don.getItems().size()).append(',')
                    .append("\"items\":[");
            List<FoodItem> dItems = don.getItems();
            for (int j = 0; j < dItems.size(); j++) {
                if (j > 0) sb.append(',');
                appendFoodItem(sb, dItems.get(j), now);
            }
            sb.append("]}");
        }
        sb.append("],");

        // Distributions
        List<Distribution> dists = service.getDistributions();
        sb.append("\"distributions\":[");
        for (int i = 0; i < dists.size(); i++) {
            Distribution d = dists.get(i);
            if (i > 0) sb.append(',');
            sb.append('{')
                    .append("\"id\":").append(JsonUtil.q(d.getId())).append(',')
                    .append("\"recipientName\":").append(JsonUtil.q(d.getRecipient().getName())).append(',')
                    .append("\"recipientType\":").append(JsonUtil.q(d.getRecipient().getTypeLabel())).append(',')
                    .append("\"foodName\":").append(JsonUtil.q(d.getFoodItem().getName())).append(',')
                    .append("\"category\":").append(JsonUtil.q(d.getFoodItem().getCategory().getLabel())).append(',')
                    .append("\"portions\":").append(d.getPortions()).append(',')
                    .append("\"statusCode\":").append(JsonUtil.q(d.getStatus().name())).append(',')
                    .append("\"statusLabel\":").append(JsonUtil.q(d.getStatus().getLabel())).append(',')
                    .append("\"plannedAt\":").append(JsonUtil.q(d.getPlannedAt().format(FMT))).append(',')
                    .append("\"deliveredAt\":").append(d.getDeliveredAt() == null ? "null" : JsonUtil.q(d.getDeliveredAt().format(FMT)))
                    .append('}');
        }
        sb.append("],");

        // Strategies
        sb.append("\"strategies\":[");
        for (int i = 0; i < strategies.size(); i++) {
            DistributionStrategy st = strategies.get(i);
            if (i > 0) sb.append(',');
            sb.append('{')
                    .append("\"index\":").append(i).append(',')
                    .append("\"name\":").append(JsonUtil.q(st.getName())).append(',')
                    .append("\"description\":").append(JsonUtil.q(st.getDescription()))
                    .append('}');
        }
        sb.append("]}");
        return sb.toString();
    }

    private void appendFoodItem(StringBuilder sb, FoodItem item, LocalDateTime now) {
        sb.append('{')
                .append("\"id\":").append(JsonUtil.q(item.getId())).append(',')
                .append("\"name\":").append(JsonUtil.q(item.getName())).append(',')
                .append("\"category\":").append(JsonUtil.q(item.getCategory().getLabel())).append(',')
                .append("\"donorName\":").append(JsonUtil.q(item.getDonor().getName())).append(',')
                .append("\"remainingPortions\":").append(item.getRemainingPortions()).append(',')
                .append("\"totalPortions\":").append(item.getTotalPortions()).append(',')
                .append("\"wastedPortions\":").append(item.getWastedPortions()).append(',')
                .append("\"deadline\":").append(JsonUtil.q(item.getConsumptionDeadline().format(FMT))).append(',')
                .append("\"minutesRemaining\":").append(item.minutesUntilDeadline(now)).append(',')
                .append("\"safetyBufferMinutes\":").append(item.getSafetyBufferMinutes()).append(',')
                .append("\"requiresColdStorage\":").append(item.requiresColdStorage()).append(',')
                .append("\"safe\":").append(item.isSafeForDistribution(now)).append(',')
                .append("\"urgency\":").append(JsonUtil.q(item.getUrgencyLabel(now)))
                .append('}');
    }

    // ------------------------------------------------------------------ HTTP Helpers

    private boolean requireMethod(HttpExchange ex, String method) throws IOException {
        if (!method.equalsIgnoreCase(ex.getRequestMethod())) {
            sendError(ex, 405, "Method Not Allowed");
            return false;
        }
        return true;
    }

    private String readBody(HttpExchange ex) throws IOException {
        try (InputStream is = ex.getRequestBody()) {
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private void sendError(HttpExchange ex, int status, String message) throws IOException {
        sendJson(ex, status, "{\"ok\":false,\"error\":" + JsonUtil.q(message == null ? "Terjadi kesalahan." : message) + "}");
    }

    private void sendJson(HttpExchange ex, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static String str(Map<String, Object> m, String key) {
        Object v = m.get(key);
        return v == null ? "" : String.valueOf(v);
    }

    private static int num(Map<String, Object> m, String key, int def) {
        Object v = m.get(key);
        if (v instanceof Number) return ((Number) v).intValue();
        if (v == null) return def;
        try {
            return Integer.parseInt(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static boolean bool(Map<String, Object> m, String key) {
        Object v = m.get(key);
        if (v instanceof Boolean) return (Boolean) v;
        return "true".equalsIgnoreCase(String.valueOf(v));
    }

    // ------------------------------------------------------------------ Minimal JSON Parser & Escaper

    private static final class JsonUtil {
        private final String s;
        private int pos;

        private JsonUtil(String s) {
            this.s = s == null ? "" : s;
        }

        static String q(String v) {
            return "\"" + esc(v) + "\"";
        }

        static String esc(String v) {
            if (v == null) return "";
            StringBuilder sb = new StringBuilder(v.length());
            for (int i = 0; i < v.length(); i++) {
                char c = v.charAt(i);
                switch (c) {
                    case '"': sb.append("\\\""); break;
                    case '\\': sb.append("\\\\"); break;
                    case '\b': sb.append("\\b"); break;
                    case '\f': sb.append("\\f"); break;
                    case '\n': sb.append("\\n"); break;
                    case '\r': sb.append("\\r"); break;
                    case '\t': sb.append("\\t"); break;
                    default:
                        if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                        else sb.append(c);
                }
            }
            return sb.toString();
        }

        @SuppressWarnings("unchecked")
        static Map<String, Object> parseObject(String json) {
            JsonUtil p = new JsonUtil(json);
            Object val = p.readValue();
            if (val instanceof Map) return (Map<String, Object>) val;
            throw new IllegalArgumentException("Expected JSON object");
        }

        private void skipWs() {
            while (pos < s.length() && Character.isWhitespace(s.charAt(pos))) pos++;
        }

        private Object readValue() {
            skipWs();
            if (pos >= s.length()) throw new IllegalArgumentException("Unexpected end of JSON");
            char c = s.charAt(pos);
            if (c == '{') return readObject();
            if (c == '[') return readArray();
            if (c == '"') return readString();
            if (c == 't' || c == 'f') return readBoolean();
            if (c == 'n') {
                pos += 4;
                return null;
            }
            return readNumber();
        }

        private Map<String, Object> readObject() {
            Map<String, Object> map = new LinkedHashMap<>();
            pos++; // '{'
            skipWs();
            if (pos < s.length() && s.charAt(pos) == '}') {
                pos++;
                return map;
            }
            while (pos < s.length()) {
                skipWs();
                String key = readString();
                skipWs();
                if (pos >= s.length() || s.charAt(pos) != ':') throw new IllegalArgumentException("Expected ':'");
                pos++;
                Object val = readValue();
                map.put(key, val);
                skipWs();
                if (pos < s.length() && s.charAt(pos) == ',') {
                    pos++;
                } else if (pos < s.length() && s.charAt(pos) == '}') {
                    pos++;
                    break;
                } else {
                    throw new IllegalArgumentException("Malformed JSON object");
                }
            }
            return map;
        }

        private List<Object> readArray() {
            List<Object> list = new ArrayList<>();
            pos++; // '['
            skipWs();
            if (pos < s.length() && s.charAt(pos) == ']') {
                pos++;
                return list;
            }
            while (pos < s.length()) {
                list.add(readValue());
                skipWs();
                if (pos < s.length() && s.charAt(pos) == ',') {
                    pos++;
                } else if (pos < s.length() && s.charAt(pos) == ']') {
                    pos++;
                    break;
                } else {
                    throw new IllegalArgumentException("Malformed JSON array");
                }
            }
            return list;
        }

        private String readString() {
            if (s.charAt(pos) != '"') throw new IllegalArgumentException("Expected '\"'");
            pos++;
            StringBuilder sb = new StringBuilder();
            while (pos < s.length()) {
                char c = s.charAt(pos++);
                if (c == '"') return sb.toString();
                if (c == '\\') {
                    char e = s.charAt(pos++);
                    switch (e) {
                        case '"': sb.append('"'); break;
                        case '\\': sb.append('\\'); break;
                        case '/': sb.append('/'); break;
                        case 'b': sb.append('\b'); break;
                        case 'f': sb.append('\f'); break;
                        case 'n': sb.append('\n'); break;
                        case 'r': sb.append('\r'); break;
                        case 't': sb.append('\t'); break;
                        case 'u':
                            sb.append((char) Integer.parseInt(s.substring(pos, pos + 4), 16));
                            pos += 4;
                            break;
                        default: sb.append(e);
                    }
                } else {
                    sb.append(c);
                }
            }
            throw new IllegalArgumentException("Unterminated string");
        }

        private Boolean readBoolean() {
            if (s.startsWith("true", pos)) {
                pos += 4;
                return Boolean.TRUE;
            }
            if (s.startsWith("false", pos)) {
                pos += 5;
                return Boolean.FALSE;
            }
            throw new IllegalArgumentException("Invalid boolean");
        }

        private Number readNumber() {
            int start = pos;
            while (pos < s.length()) {
                char c = s.charAt(pos);
                if ((c >= '0' && c <= '9') || c == '-' || c == '+' || c == '.' || c == 'e' || c == 'E') pos++;
                else break;
            }
            String num = s.substring(start, pos);
            if (num.contains(".") || num.contains("e") || num.contains("E")) return Double.parseDouble(num);
            return Long.parseLong(num);
        }
    }
}
