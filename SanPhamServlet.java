package com.example.duan.controller.SanPham;

import com.example.duan.entity.*;
import com.example.duan.repository.SanPham.*;
import com.google.gson.Gson;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.Part;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@WebServlet(name = "SanPhamServlet", value = {
        "/san-pham/hien-thi",
        "/san-pham/xoa",
        "/san-pham/add",
        "/san-pham/detail",

        "/san-pham/xuat-excel",
        "/san-pham/tim-kiem-goi-y",
        "/san-pham/them-form",
        "/san-pham/chi-tiet/doi-trang-thai",
        "/san-pham/chi-tiet/get",     // ✅ THÊM
        "/san-pham/chi-tiet/sua",
        "/san-pham/bien-the",
})

@MultipartConfig(
        maxFileSize = 5 * 1024 * 1024,      // 5MB / ảnh
        maxRequestSize = 50 * 1024 * 1024   // 50MB / request
)
//@MultipartConfig
public class SanPhamServlet extends HttpServlet {

    private SanPhamRepo sanPhamRepo = new SanPhamRepo();
    private DanhMucRepo danhMucRepo = new DanhMucRepo();
    private ThuongHieuRepo thuongHieuRepo = new ThuongHieuRepo();
    private ChatLieuRepo chatLieuRepo = new ChatLieuRepo();
    private LoaiGongRepo loaiGongRepo = new LoaiGongRepo();
    private MauSacRepo mauSacRepo = new MauSacRepo();
    private KichThuocRepo kichThuocRepo = new KichThuocRepo();
    private SanPhamChiTietRepo sanPhamChiTietRepo = new SanPhamChiTietRepo();
    private final HinhAnhSanPhamRepo hinhAnhSanPhamRepo = new HinhAnhSanPhamRepo();
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String uri = request.getRequestURI();
        if (uri.contains("/san-pham/bien-the")) {     // ✅ THÊM
            this.danhSachBienThe(request, response);
        } else if (uri.contains("/chi-tiet/get")) {           // ✅ THÊM — đặt trước "/chi-tiet/doi-trang-thai" vì cùng chứa "/chi-tiet/"
            this.layChiTietBienThe(request, response);
        } else if (uri.contains("/chi-tiet/doi-trang-thai")) {   // ✅ THÊM
            this.doiTrangThaiBienThe(request, response);
        } else if (uri.contains("/them-form")) {
            this.hienThiFormThem(request, response);
        } else  if (uri.contains("/detail")) {
            this.chiTietSanPham(request, response);
        } else if (uri.contains("/xoa")) {
            this.xoaSanPham(request, response);
        } else if (uri.contains("/doi-trang-thai")) {
            this.doiTrangThaiSanPham(request, response);
        } else if (uri.contains("/xuat-excel")) {
            this.xuatExcel(request, response);
        } else if (uri.contains("/tim-kiem-goi-y")) {   // ✅ thêm nhánh này
            this.timKiemGoiY(request, response);
        } else {
            this.hienThiDanhSach(request, response);
        }
    }

    private void danhSachBienThe(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        List<SanPhamChiTiet> allBienThe = sanPhamChiTietRepo.getAllWithDetails();
        if (allBienThe == null) allBienThe = new ArrayList<>();

        // Ảnh của từng biến thể
        Map<Integer, String> anhMap = new HashMap<>();
        List<Integer> spctIds = allBienThe.stream().map(SanPhamChiTiet::getId).collect(Collectors.toList());
        List<HinhAnhSanPham> allAnh = hinhAnhSanPhamRepo.getBySanPhamChiTietIds(spctIds);
        for (HinhAnhSanPham anh : allAnh) {
            if (anh.getSanPhamChiTiet() == null) continue;
            Integer spctId = anh.getSanPhamChiTiet().getId();
            if (Boolean.TRUE.equals(anh.getAnhChinh()) || !anhMap.containsKey(spctId)) {
                anhMap.put(spctId, anh.getDuongDan());
            }
        }

        // ===== Đọc tham số lọc =====
        String keyword = request.getParameter("keyword");
        String mauSacIdStr = request.getParameter("mauSacId");
        String kichThuocIdStr = request.getParameter("kichThuocId");
        String tonKhoMoc = request.getParameter("tonKhoMoc");
        String trangThaiStr = request.getParameter("trangThai");
        String giaTuStr = request.getParameter("giaTu");
        String giaDenStr = request.getParameter("giaDen");

        if (keyword != null) keyword = keyword.trim().toLowerCase();
        if (keyword != null && keyword.isEmpty()) keyword = null;
        if (mauSacIdStr != null && mauSacIdStr.trim().isEmpty()) mauSacIdStr = null;
        if (kichThuocIdStr != null && kichThuocIdStr.trim().isEmpty()) kichThuocIdStr = null;
        if (tonKhoMoc != null && tonKhoMoc.trim().isEmpty()) tonKhoMoc = null;
        if (trangThaiStr == null || trangThaiStr.trim().isEmpty()) trangThaiStr = "tat-ca";

        BigDecimal giaTu = null, giaDen = null;
        try { if (giaTuStr != null && !giaTuStr.trim().isEmpty()) giaTu = new BigDecimal(giaTuStr.trim()); } catch (Exception ignored) {}
        try { if (giaDenStr != null && !giaDenStr.trim().isEmpty()) giaDen = new BigDecimal(giaDenStr.trim()); } catch (Exception ignored) {}

        BigDecimal giaMax = BigDecimal.ZERO;
        for (SanPhamChiTiet spct : allBienThe) {
            if (spct.getGiaBan() != null && spct.getGiaBan().compareTo(giaMax) > 0) giaMax = spct.getGiaBan();
        }

        final String kw = keyword;
        List<SanPhamChiTiet> filtered = new ArrayList<>();
        for (SanPhamChiTiet spct : allBienThe) {
            boolean matches = true;

            if (kw != null) {
                String sku = spct.getSku() != null ? spct.getSku().toLowerCase() : "";
                String ma = (spct.getSanPham() != null && spct.getSanPham().getMa() != null) ? spct.getSanPham().getMa().toLowerCase() : "";
                String ten = (spct.getSanPham() != null && spct.getSanPham().getTen() != null) ? spct.getSanPham().getTen().toLowerCase() : "";
                String tenMau = (spct.getMauSac() != null && spct.getMauSac().getTen() != null) ? spct.getMauSac().getTen().toLowerCase() : "";
                String tenKt = (spct.getKichThuoc() != null && spct.getKichThuoc().getTen() != null) ? spct.getKichThuoc().getTen().toLowerCase() : "";
                if (!sku.contains(kw) && !ma.contains(kw) && !ten.contains(kw) && !tenMau.contains(kw) && !tenKt.contains(kw)) matches = false;
            }
            if (matches && mauSacIdStr != null) {
                if (spct.getMauSac() == null || !spct.getMauSac().getId().toString().equals(mauSacIdStr)) matches = false;
            }
            if (matches && kichThuocIdStr != null) {
                if (spct.getKichThuoc() == null || !spct.getKichThuoc().getId().toString().equals(kichThuocIdStr)) matches = false;
            }
            if (matches && !trangThaiStr.equals("tat-ca")) {
                boolean conHang = Boolean.TRUE.equals(spct.getTrangThai());
                if (trangThaiStr.equals("con-hang") && !conHang) matches = false;
                if (trangThaiStr.equals("het-hang") && conHang) matches = false;
            }
            if (matches && tonKhoMoc != null) {
                int sl = spct.getSoLuong() != null ? spct.getSoLuong() : 0;
                switch (tonKhoMoc) {
                    case "duoi-10": if (sl >= 10) matches = false; break;
                    case "10-50": if (sl < 10 || sl > 50) matches = false; break;
                    case "tren-50": if (sl <= 50) matches = false; break;
                }
            }
            if (matches && (giaTu != null || giaDen != null)) {
                BigDecimal gia = spct.getGiaBan() != null ? spct.getGiaBan() : BigDecimal.ZERO;
                if (giaTu != null && gia.compareTo(giaTu) < 0) matches = false;
                if (matches && giaDen != null && gia.compareTo(giaDen) > 0) matches = false;
            }

            if (matches) filtered.add(spct);
        }

        // ===== Phân trang =====
        int total = filtered.size();
        String pageSizeStr = request.getParameter("pageSize");
        int pageSize = 10;
        try { if (pageSizeStr != null && !pageSizeStr.trim().isEmpty()) pageSize = Integer.parseInt(pageSizeStr.trim()); } catch (Exception ignored) {}

        int totalPages = (int) Math.ceil((double) total / pageSize);
        if (totalPages < 1) totalPages = 1;

        String pageParam = request.getParameter("trang");
        int currentPage = 1;
        try { if (pageParam != null) currentPage = Integer.parseInt(pageParam); } catch (Exception ignored) {}
        if (currentPage < 1) currentPage = 1;
        if (currentPage > totalPages) currentPage = totalPages;

        int fromIndex = (currentPage - 1) * pageSize;
        int toIndex = Math.min(fromIndex + pageSize, total);
        List<SanPhamChiTiet> pagedItems = fromIndex < total ? filtered.subList(fromIndex, toIndex) : new ArrayList<>();

        request.setAttribute("items", pagedItems);
        request.setAttribute("anhMap", anhMap);
        request.setAttribute("totalItems", total);
        request.setAttribute("tht", currentPage);
        request.setAttribute("tst", totalPages);
        request.setAttribute("pageSizeAttr", pageSize);
        request.setAttribute("giaMax", giaMax);
        request.setAttribute("listMauSac", mauSacRepo.getAll());
        request.setAttribute("listKichThuoc", kichThuocRepo.getAll());
        request.setAttribute("keywordAttr", request.getParameter("keyword") != null ? request.getParameter("keyword") : "");
        request.setAttribute("mauSacIdAttr", mauSacIdStr != null ? mauSacIdStr : "");
        request.setAttribute("kichThuocIdAttr", kichThuocIdStr != null ? kichThuocIdStr : "");
        request.setAttribute("tonKhoMocAttr", tonKhoMoc != null ? tonKhoMoc : "");
        request.setAttribute("trangThaiAttr", trangThaiStr);
        request.setAttribute("giaTuAttr", giaTuStr != null ? giaTuStr : "");
        request.setAttribute("giaDenAttr", giaDenStr != null ? giaDenStr : "");

        request.getRequestDispatcher("/SANPHAM/bienthe.jsp").forward(request, response);
    }

    // ✅ Trả JSON dữ liệu 1 biến thể để đổ vào form Sửa
    private void layChiTietBienThe(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setContentType("application/json;charset=UTF-8");
        response.setCharacterEncoding("UTF-8");

        try {
            int id = Integer.parseInt(request.getParameter("id"));
            SanPhamChiTiet spct = sanPhamChiTietRepo.getOneWithDetails(id);
            if (spct == null) {
                response.getWriter().write("{\"success\": false, \"message\": \"Không tìm thấy biến thể\"}");
                return;
            }

            HinhAnhSanPham anh = hinhAnhSanPhamRepo.getOneBySanPhamChiTietId(id);

            Map<String, Object> data = new HashMap<>();
            data.put("success", true);
            data.put("id", spct.getId());
            data.put("sku", spct.getSku());
            data.put("soLuong", spct.getSoLuong());
            data.put("giaBan", spct.getGiaBan());
            data.put("trangThai", spct.getTrangThai());
            data.put("mauSacId", spct.getMauSac() != null ? spct.getMauSac().getId() : null);
            data.put("kichThuocId", spct.getKichThuoc() != null ? spct.getKichThuoc().getId() : null);
            data.put("anhUrl", anh != null ? anh.getDuongDan() : null);

            new Gson().toJson(data, response.getWriter());
        } catch (Exception e) {
            e.printStackTrace();
            response.getWriter().write("{\"success\": false, \"message\": \"Lỗi máy chủ\"}");
        }
    }

    private void doiTrangThaiBienThe(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setContentType("application/json;charset=UTF-8");
        try {
            int id = Integer.parseInt(request.getParameter("id"));
            boolean trangThai = Boolean.parseBoolean(request.getParameter("trangThai"));

            sanPhamChiTietRepo.updateTrangThai(id, trangThai);

            response.getWriter().write("{\"success\": true}");
        } catch (Exception e) {
            e.printStackTrace();
            response.getWriter().write("{\"success\": false, \"message\": \"Lỗi máy chủ\"}");
        }
    }

    private void hienThiFormThem(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        request.setAttribute("listDanhMuc", danhMucRepo.getAll());
        request.setAttribute("listLoaiGong", loaiGongRepo.getAll());
        request.setAttribute("listMauSac", mauSacRepo.getAll());
        request.setAttribute("listChatLieu", chatLieuRepo.getAll());
        request.setAttribute("listKichThuoc", kichThuocRepo.getAll());
        request.setAttribute("listThuongHieu", thuongHieuRepo.getAll());
        request.getRequestDispatcher("/SANPHAM/themSanPham.jsp").forward(request, response);
    }

    // Trả về mảng [giaMin, giaMax] của các biến thể đang active thuộc 1 sản phẩm
// Trả về null nếu sản phẩm chưa có biến thể nào
    private BigDecimal[] tinhKhoangGia(int sanPhamId) {
        List<SanPhamChiTiet> dsBienThe = sanPhamChiTietRepo.getBySanPhamId(sanPhamId);
        if (dsBienThe == null || dsBienThe.isEmpty()) return null;

        BigDecimal min = null, max = null;
        for (SanPhamChiTiet spct : dsBienThe) {
            BigDecimal gia = spct.getGiaBan();
            if (gia == null) continue;
            if (min == null || gia.compareTo(min) < 0) min = gia;
            if (max == null || gia.compareTo(max) > 0) max = gia;
        }
        if (min == null) return null;
        return new BigDecimal[]{min, max};
    }
    private BigDecimal tinhGiaMax() {
        List<Object[]> allItems = sanPhamRepo.getAllWithTotalStock();
        if (allItems == null) return BigDecimal.ZERO;

        BigDecimal max = BigDecimal.ZERO;
        for (Object[] row : allItems) {
            SanPham sp = (SanPham) row[0];
            BigDecimal[] khoangGia = tinhKhoangGia(sp.getId());
            if (khoangGia != null && khoangGia[1] != null && khoangGia[1].compareTo(max) > 0) {
                max = khoangGia[1];
            }
        }
        return max;
    }

    private void timKiemGoiY(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String q = request.getParameter("q");
        if (q != null) q = q.trim().toLowerCase();

        List<Object[]> allItems = sanPhamRepo.getAllWithTotalStock();
        if (allItems == null) allItems = new ArrayList<>();

        final String keyword = q;
        List<Map<String, String>> ketQua = allItems.stream()
                .map(row -> (SanPham) row[0])
                .filter(sp -> {
                    if (keyword == null || keyword.isEmpty()) return false;
                    boolean matchMa = sp.getMa() != null && sp.getMa().toLowerCase().contains(keyword);
                    boolean matchTen = sp.getTen() != null && sp.getTen().toLowerCase().contains(keyword);
                    return matchMa || matchTen;
                })
                .limit(10) // giới hạn 10 gợi ý
                .map(sp -> {
                    Map<String, String> item = new java.util.HashMap<>();
                    item.put("ma", sp.getMa() != null ? sp.getMa() : "");
                    item.put("ten", sp.getTen() != null ? sp.getTen() : "");
                    return item;
                })
                .collect(Collectors.toList());

        response.setContentType("application/json; charset=UTF-8");
        response.setCharacterEncoding("UTF-8");
        new Gson().toJson(ketQua, response.getWriter());
    }

    private void xuatExcel(HttpServletRequest request, HttpServletResponse response) throws IOException {
        List<Object[]> danhSach = layDanhSachDaLoc(request);

        java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();

        try (org.apache.poi.xssf.usermodel.XSSFWorkbook workbook = new org.apache.poi.xssf.usermodel.XSSFWorkbook()) {
            org.apache.poi.ss.usermodel.Sheet sheet = workbook.createSheet("Danh sách sản phẩm");

            org.apache.poi.ss.usermodel.CellStyle headerStyle = workbook.createCellStyle();
            org.apache.poi.ss.usermodel.Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);

            String[] headers = {"ID", "Mã sản phẩm", "Tên sản phẩm", "Danh mục", "Thương hiệu",
                    "Chất liệu", "Tồn kho", "Trạng thái"};
            org.apache.poi.ss.usermodel.Row headerRow = sheet.createRow(0);
            for (int i = 0; i < headers.length; i++) {
                org.apache.poi.ss.usermodel.Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }

            int rowIdx = 1;
            for (Object[] row : danhSach) {
                SanPham sp = (SanPham) row[0];
                Integer tonKho = (Integer) row[1];

                org.apache.poi.ss.usermodel.Row dataRow = sheet.createRow(rowIdx++);
                dataRow.createCell(0).setCellValue(sp.getId());
                dataRow.createCell(1).setCellValue(sp.getMa() != null ? sp.getMa() : "");
                dataRow.createCell(2).setCellValue(sp.getTen() != null ? sp.getTen() : "");
                dataRow.createCell(3).setCellValue(sp.getDanhMuc() != null ? sp.getDanhMuc().getTen() : "Chưa phân loại");
                dataRow.createCell(4).setCellValue(sp.getThuongHieu() != null ? sp.getThuongHieu().getTen() : "Trống");
                dataRow.createCell(5).setCellValue(sp.getChatLieu() != null ? sp.getChatLieu().getTen() : "Trống");
                dataRow.createCell(6).setCellValue(tonKho != null ? tonKho : 0);
                dataRow.createCell(7).setCellValue(Boolean.TRUE.equals(sp.getTrangThai()) ? "Kinh doanh" : "Ngừng kinh doanh");
            }

            // Set độ rộng cột cố định thay vì autoSizeColumn (tránh lỗi Headless trên server)
            int[] widths = {2500, 4000, 8000, 4000, 4000, 4000, 3000, 5000};
            for (int i = 0; i < headers.length; i++) {
                sheet.setColumnWidth(i, widths[i]);
            }

            workbook.write(bos); // chỉ ghi vào buffer, chưa đụng tới response

        } catch (Exception e) {
            e.printStackTrace();
            // Chưa hề set header nào trên response -> có thể trả lỗi bình thường, không làm hỏng file
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Xuất Excel thất bại");
            return;
        }

        // Build thành công hoàn toàn mới set header và ghi ra response
        byte[] data = bos.toByteArray();
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader("Content-Disposition", "attachment; filename=danh-sach-san-pham.xlsx");
        response.setContentLength(data.length);
        response.getOutputStream().write(data);
        response.getOutputStream().flush();
    }



    private void chiTietSanPham(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        String idStr = request.getParameter("id");
        if (idStr == null || idStr.trim().isEmpty()) {
            response.sendRedirect(request.getContextPath() + "/san-pham/hien-thi");
            return;
        }

        int id;
        try {
            id = Integer.parseInt(idStr);
        } catch (Exception e) {
            response.sendRedirect(request.getContextPath() + "/san-pham/hien-thi");
            return;
        }

        SanPham sp = sanPhamRepo.getOne(id);
        if (sp == null) {
            response.sendRedirect(request.getContextPath() + "/san-pham/hien-thi");
            return;
        }

        List<SanPhamChiTiet> allBienThe = sanPhamChiTietRepo.getBySanPhamId(id);
        if (allBienThe == null) allBienThe = new ArrayList<>();
        Map<Integer, String> anhMap = new HashMap<>();
        List<Integer> spctIds = allBienThe.stream()
                .map(SanPhamChiTiet::getId)
                .collect(Collectors.toList());
        List<HinhAnhSanPham> allAnh = hinhAnhSanPhamRepo.getBySanPhamChiTietIds(spctIds);
        for (HinhAnhSanPham anh : allAnh) {
            if (anh.getSanPhamChiTiet() == null) continue;
            Integer spctId = anh.getSanPhamChiTiet().getId();
            if (Boolean.TRUE.equals(anh.getAnhChinh()) || !anhMap.containsKey(spctId)) {
                anhMap.put(spctId, anh.getDuongDan());
            }
        }
        // ===== Đọc tham số lọc =====
        String keyword = request.getParameter("keyword");
        String mauSacIdStr = request.getParameter("mauSacId");
        String kichThuocIdStr = request.getParameter("kichThuocId");
        String tonKhoMoc = request.getParameter("tonKhoMoc");
        String trangThaiStr = request.getParameter("trangThai");
        String giaTuStr = request.getParameter("giaTu");
        String giaDenStr = request.getParameter("giaDen");

        if (keyword != null) keyword = keyword.trim().toLowerCase();
        if (keyword != null && keyword.isEmpty()) keyword = null;
        if (mauSacIdStr != null && mauSacIdStr.trim().isEmpty()) mauSacIdStr = null;
        if (kichThuocIdStr != null && kichThuocIdStr.trim().isEmpty()) kichThuocIdStr = null;
        if (tonKhoMoc != null && tonKhoMoc.trim().isEmpty()) tonKhoMoc = null;
        if (trangThaiStr == null || trangThaiStr.trim().isEmpty()) trangThaiStr = "tat-ca";

        BigDecimal giaTu = null, giaDen = null;
        try { if (giaTuStr != null && !giaTuStr.trim().isEmpty()) giaTu = new BigDecimal(giaTuStr.trim()); } catch (Exception ignored) {}
        try { if (giaDenStr != null && !giaDenStr.trim().isEmpty()) giaDen = new BigDecimal(giaDenStr.trim()); } catch (Exception ignored) {}

        // Tính giá max để hiển thị slider
        BigDecimal giaMax = BigDecimal.ZERO;
        for (SanPhamChiTiet spct : allBienThe) {
            if (spct.getGiaBan() != null && spct.getGiaBan().compareTo(giaMax) > 0) giaMax = spct.getGiaBan();
        }

        // ===== Lọc =====
        List<SanPhamChiTiet> filtered = new ArrayList<>();
        for (SanPhamChiTiet spct : allBienThe) {
            boolean matches = true;

            if (keyword != null) {
                String sku = spct.getSku() != null ? spct.getSku().toLowerCase() : "";
                String tenMau = (spct.getMauSac() != null && spct.getMauSac().getTen() != null) ? spct.getMauSac().getTen().toLowerCase() : "";
                String tenKt = (spct.getKichThuoc() != null && spct.getKichThuoc().getTen() != null) ? spct.getKichThuoc().getTen().toLowerCase() : "";
                if (!sku.contains(keyword) && !tenMau.contains(keyword) && !tenKt.contains(keyword)) matches = false;
            }
            if (matches && mauSacIdStr != null) {
                if (spct.getMauSac() == null || !spct.getMauSac().getId().toString().equals(mauSacIdStr)) matches = false;
            }
            if (matches && kichThuocIdStr != null) {
                if (spct.getKichThuoc() == null || !spct.getKichThuoc().getId().toString().equals(kichThuocIdStr)) matches = false;
            }
            if (matches && !trangThaiStr.equals("tat-ca")) {
                boolean conHang = Boolean.TRUE.equals(spct.getTrangThai());
                if (trangThaiStr.equals("con-hang") && !conHang) matches = false;
                if (trangThaiStr.equals("het-hang") && conHang) matches = false;
            }
            if (matches && tonKhoMoc != null) {
                int sl = spct.getSoLuong() != null ? spct.getSoLuong() : 0;
                switch (tonKhoMoc) {
                    case "duoi-10": if (sl >= 10) matches = false; break;
                    case "10-50": if (sl < 10 || sl > 50) matches = false; break;
                    case "tren-50": if (sl <= 50) matches = false; break;
                }
            }
            if (matches && (giaTu != null || giaDen != null)) {
                BigDecimal gia = spct.getGiaBan() != null ? spct.getGiaBan() : BigDecimal.ZERO;
                if (giaTu != null && gia.compareTo(giaTu) < 0) matches = false;
                if (matches && giaDen != null && gia.compareTo(giaDen) > 0) matches = false;
            }

            if (matches) filtered.add(spct);
        }

        // ===== Phân trang =====
        int total = filtered.size();
        String pageSizeStr = request.getParameter("pageSize");
        int pageSize = 10;
        try { if (pageSizeStr != null && !pageSizeStr.trim().isEmpty()) pageSize = Integer.parseInt(pageSizeStr.trim()); } catch (Exception ignored) {}

        int totalPages = (int) Math.ceil((double) total / pageSize);
        if (totalPages < 1) totalPages = 1;

        String pageParam = request.getParameter("trang");
        int currentPage = 1;
        try { if (pageParam != null) currentPage = Integer.parseInt(pageParam); } catch (Exception ignored) {}
        if (currentPage < 1) currentPage = 1;
        if (currentPage > totalPages) currentPage = totalPages;

        int fromIndex = (currentPage - 1) * pageSize;
        int toIndex = Math.min(fromIndex + pageSize, total);
        List<SanPhamChiTiet> pagedItems = fromIndex < total ? filtered.subList(fromIndex, toIndex) : new ArrayList<>();

        // ===== Đẩy dữ liệu ra JSP =====
        request.setAttribute("sp", sp);
        request.setAttribute("items", pagedItems);
        request.setAttribute("totalItems", total);
        request.setAttribute("tht", currentPage);
        request.setAttribute("tst", totalPages);
        request.setAttribute("pageSizeAttr", pageSize);
        request.setAttribute("giaMax", giaMax);
        request.setAttribute("listMauSac", mauSacRepo.getAll());
        request.setAttribute("listKichThuoc", kichThuocRepo.getAll());
        request.setAttribute("keywordAttr", request.getParameter("keyword") != null ? request.getParameter("keyword") : "");
        request.setAttribute("mauSacIdAttr", mauSacIdStr != null ? mauSacIdStr : "");
        request.setAttribute("kichThuocIdAttr", kichThuocIdStr != null ? kichThuocIdStr : "");
        request.setAttribute("tonKhoMocAttr", tonKhoMoc != null ? tonKhoMoc : "");
        request.setAttribute("trangThaiAttr", trangThaiStr);
        request.setAttribute("giaTuAttr", giaTuStr != null ? giaTuStr : "");
        request.setAttribute("giaDenAttr", giaDenStr != null ? giaDenStr : "");

        request.setAttribute("anhMap", anhMap);

        request.getRequestDispatcher("/SANPHAM/detail.jsp").forward(request, response);

    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String uri = request.getRequestURI();

        if ("/san-pham/doi-trang-thai".equals(uri)) {
            doiTrangThaiSanPham(request, response);
        } else if (uri.contains("/chi-tiet/sua")) {           // ✅ THÊM
            this.suaBienThe(request, response);
        } else if (uri.contains("/add")) {
            this.themSanPham(request, response);
        }
    }

    private void doiTrangThaiSanPham(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setContentType("application/json;charset=UTF-8");
        try {
            int id = Integer.parseInt(request.getParameter("id"));
            boolean trangThai = Boolean.parseBoolean(request.getParameter("trangThai"));

            sanPhamRepo.updateTrangThai(id, trangThai);

            // Bắt buộc phải có dòng này để trả về JSON cho JS
            response.getWriter().write("{\"success\": true}");
        } catch (Exception e) {
            e.printStackTrace();
            response.getWriter().write("{\"success\": false}");
        }
    }

    private void suaBienThe(HttpServletRequest request, HttpServletResponse response) throws IOException, ServletException {
        response.setContentType("application/json;charset=UTF-8");
        response.setCharacterEncoding("UTF-8");

        try {
            int id = Integer.parseInt(request.getParameter("id"));
            SanPhamChiTiet spct = sanPhamChiTietRepo.getOneWithDetails(id);
            if (spct == null) {
                response.getWriter().write("{\"success\": false, \"message\": \"Không tìm thấy biến thể\"}");
                return;
            }

            String kichThuocId = request.getParameter("kichThuocId");
            String mauSacId = request.getParameter("mauSacId");
            String soLuongStr = request.getParameter("soLuong");
            String giaBanStr = request.getParameter("giaBan");
            String trangThaiStr = request.getParameter("trangThai");

            if (kichThuocId != null && !kichThuocId.isEmpty()) {
                spct.setKichThuoc(kichThuocRepo.getOne(Integer.parseInt(kichThuocId)));
            }
            if (mauSacId != null && !mauSacId.isEmpty()) {
                spct.setMauSac(mauSacRepo.getOne(Integer.parseInt(mauSacId)));
            }
            spct.setSoLuong(parseIntSafe(soLuongStr, spct.getSoLuong() != null ? spct.getSoLuong() : 0));
            spct.setGiaBan(parseDecimalSafe(giaBanStr));
            spct.setTrangThai("true".equalsIgnoreCase(trangThaiStr));

            sanPhamChiTietRepo.update(spct);

            // Nếu có upload ảnh mới thì thay thế/tạo ảnh cho biến thể này
            Part anhPart = request.getPart("anhBienThe");
            if (anhPart != null && anhPart.getSize() > 0) {
                String uploadDir = getServletContext().getRealPath("/") + "images" + File.separator + "sanpham";
                File dir = new File(uploadDir);
                if (!dir.exists()) dir.mkdirs();

                String submittedName = anhPart.getSubmittedFileName();
                String ext = "";
                if (submittedName != null && submittedName.contains(".")) {
                    ext = submittedName.substring(submittedName.lastIndexOf("."));
                }
                String fileName = "sp_" + System.currentTimeMillis() + "_spct" + id + ext;

                try (InputStream is = anhPart.getInputStream()) {
                    Files.copy(is, Paths.get(uploadDir, fileName), StandardCopyOption.REPLACE_EXISTING);
                }
                String duongDanMoi = "images/sanpham/" + fileName;

                HinhAnhSanPham anhHienTai = hinhAnhSanPhamRepo.getOneBySanPhamChiTietId(id);
                if (anhHienTai != null) {
                    hinhAnhSanPhamRepo.updateDuongDan(anhHienTai.getId(), duongDanMoi);
                } else {
                    HinhAnhSanPham anhMoi = new HinhAnhSanPham();
                    anhMoi.setSanPhamChiTiet(spct);
                    anhMoi.setDuongDan(duongDanMoi);
                    anhMoi.setAnhChinh(true);
                    hinhAnhSanPhamRepo.add(anhMoi);
                }
            }

            response.getWriter().write("{\"success\": true}");
        } catch (Exception e) {
            e.printStackTrace();
            response.getWriter().write("{\"success\": false, \"message\": \"Lỗi máy chủ\"}");
        }
    }

    // Hàm dùng chung: đọc tham số lọc từ request và trả về danh sách đã lọc (chưa phân trang)
    private List<Object[]> layDanhSachDaLoc(HttpServletRequest request) {
        String keyword = request.getParameter("keyword");
        String danhMucIdStr = request.getParameter("danhMucId");
        String thuongHieuIdStr = request.getParameter("thuongHieuId");
        String chatLieuIdStr = request.getParameter("chatLieuId");
        String trangThaiStr = request.getParameter("trangThai");
        String soLuongMoc = request.getParameter("soLuongMoc");
        String giaTuStr = request.getParameter("giaTu");
        String giaDenStr = request.getParameter("giaDen");

        if (keyword != null && keyword.trim().isEmpty()) keyword = null;
        if (danhMucIdStr != null && danhMucIdStr.trim().isEmpty()) danhMucIdStr = null;
        if (thuongHieuIdStr != null && thuongHieuIdStr.trim().isEmpty()) thuongHieuIdStr = null;
        if (chatLieuIdStr != null && chatLieuIdStr.trim().isEmpty()) chatLieuIdStr = null;
        if (trangThaiStr == null || trangThaiStr.trim().isEmpty()) trangThaiStr = "tat-ca";
        if (soLuongMoc != null && soLuongMoc.trim().isEmpty()) soLuongMoc = null;

        BigDecimal giaTu = null, giaDen = null;
        try { if (giaTuStr != null && !giaTuStr.trim().isEmpty()) giaTu = new BigDecimal(giaTuStr.trim()); } catch (Exception ignored) {}
        try { if (giaDenStr != null && !giaDenStr.trim().isEmpty()) giaDen = new BigDecimal(giaDenStr.trim()); } catch (Exception ignored) {}

        List<Object[]> allItems = sanPhamRepo.getAllWithTotalStock();
        if (allItems == null) allItems = new ArrayList<>();

        List<Object[]> filteredList = new ArrayList<>();
        for (Object[] row : allItems) {
            SanPham sp = (SanPham) row[0];
            Integer tonKho = row.length > 1 ? (Integer) row[1] : 0;
            boolean matches = true;

            if (keyword != null) {
                String k = keyword.toLowerCase();
                boolean matchMa = sp.getMa() != null && sp.getMa().toLowerCase().contains(k);
                boolean matchTen = sp.getTen() != null && sp.getTen().toLowerCase().contains(k);
                if (!matchMa && !matchTen) matches = false;
            }
            if (matches && danhMucIdStr != null) {
                if (sp.getDanhMuc() == null || !sp.getDanhMuc().getId().toString().equals(danhMucIdStr)) matches = false;
            }
            if (matches && thuongHieuIdStr != null) {
                if (sp.getThuongHieu() == null || !sp.getThuongHieu().getId().toString().equals(thuongHieuIdStr)) matches = false;
            }
            if (matches && chatLieuIdStr != null) {
                if (sp.getChatLieu() == null || !sp.getChatLieu().getId().toString().equals(chatLieuIdStr)) matches = false;
            }
            if (matches && !trangThaiStr.equals("tat-ca")) {
                boolean targetStatus = trangThaiStr.equals("kinh-doanh");
                if (sp.getTrangThai() == null || sp.getTrangThai() != targetStatus) matches = false;
            }
            if (matches && soLuongMoc != null) {
                int slValue = tonKho != null ? tonKho : 0;
                switch (soLuongMoc) {
                    case "duoi-10": if (slValue >= 10) matches = false; break;
                    case "10-50": if (slValue < 10 || slValue > 50) matches = false; break;
                    case "tren-50": if (slValue <= 50) matches = false; break;
                }
            }

            // ✅ Lọc theo khoảng giá: dùng giaMin của sản phẩm để so sánh
            if (matches && (giaTu != null || giaDen != null)) {
                BigDecimal[] khoangGia = tinhKhoangGia(sp.getId());
                if (khoangGia == null) {
                    matches = false; // sản phẩm chưa có biến thể/giá -> loại khỏi kết quả lọc giá
                } else {
                    BigDecimal giaMin = khoangGia[0];
                    if (giaTu != null && giaMin.compareTo(giaTu) < 0) matches = false;
                    if (matches && giaDen != null && giaMin.compareTo(giaDen) > 0) matches = false;
                }
            }

            if (matches) filteredList.add(row);
        }
        return filteredList;
    }
    private void hienThiDanhSach(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        List<Object[]> filteredList = layDanhSachDaLoc(request);

        int totalProducts = filteredList.size();

        // ✅ pageSize động, mặc định 10 thay vì cố định 6
        String pageSizeStr = request.getParameter("pageSize");
        int pageSize = 10;
        try { if (pageSizeStr != null && !pageSizeStr.trim().isEmpty()) pageSize = Integer.parseInt(pageSizeStr.trim()); } catch (Exception ignored) {}

        int totalPages = (int) Math.ceil((double) totalProducts / pageSize);
        if (totalPages < 1) totalPages = 1;

        String pageParam = request.getParameter("trang");
        int currentPage = 1;
        try { if (pageParam != null) currentPage = Integer.parseInt(pageParam); } catch (Exception e) { currentPage = 1; }
        if (currentPage < 1) currentPage = 1;
        if (currentPage > totalPages) currentPage = totalPages;

        List<Object[]> pagedItems = new ArrayList<>();
        int fromIndex = (currentPage - 1) * pageSize;
        int toIndex = Math.min(fromIndex + pageSize, totalProducts);
        if (fromIndex < totalProducts) pagedItems = filteredList.subList(fromIndex, toIndex);

        // ✅ Tính sẵn khoảng giá cho từng sản phẩm trong trang hiện tại, để JSP tra cứu qua Map
        Map<Integer, BigDecimal[]> mapGiaTheoSanPham = new java.util.HashMap<>();
        for (Object[] row : pagedItems) {
            SanPham sp = (SanPham) row[0];
            mapGiaTheoSanPham.put(sp.getId(), tinhKhoangGia(sp.getId()));
        }

        request.setAttribute("listDanhMuc", danhMucRepo.getAll());
        request.setAttribute("listThuongHieu", thuongHieuRepo.getAll());
        request.setAttribute("listChatLieu", chatLieuRepo.getAll());
        request.setAttribute("listLoaiGong", loaiGongRepo.getAll());
        request.setAttribute("listMauSac", mauSacRepo.getAll());
        request.setAttribute("listKichThuoc", kichThuocRepo.getAll());

        request.setAttribute("items", pagedItems);
        request.setAttribute("totalProducts", totalProducts);
        request.setAttribute("tht", currentPage);
        request.setAttribute("tst", totalPages);
        request.setAttribute("keywordAttr", request.getParameter("keyword") != null ? request.getParameter("keyword") : "");
        request.setAttribute("danhMucIdAttr", request.getParameter("danhMucId") != null ? request.getParameter("danhMucId") : "");
        request.setAttribute("thuongHieuIdAttr", request.getParameter("thuongHieuId") != null ? request.getParameter("thuongHieuId") : "");
        request.setAttribute("chatLieuIdAttr", request.getParameter("chatLieuId") != null ? request.getParameter("chatLieuId") : "");
        request.setAttribute("trangThaiAttr", request.getParameter("trangThai") != null && !request.getParameter("trangThai").trim().isEmpty() ? request.getParameter("trangThai") : "tat-ca");

        // ✅ Các attribute mới cho bộ lọc nâng cao
        request.setAttribute("soLuongMocAttr", request.getParameter("soLuongMoc") != null ? request.getParameter("soLuongMoc") : "");
        request.setAttribute("giaTuAttr", request.getParameter("giaTu") != null ? request.getParameter("giaTu") : "");
        request.setAttribute("giaDenAttr", request.getParameter("giaDen") != null ? request.getParameter("giaDen") : "");
        request.setAttribute("pageSizeAttr", pageSize);
        request.setAttribute("giaMax", tinhGiaMax());
        request.setAttribute("mapGiaTheoSanPham", mapGiaTheoSanPham);

        request.getRequestDispatcher("/SANPHAM/sanpham.jsp").forward(request, response);
    }

    private void themSanPham(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");

        try {
            SanPham sp = new SanPham();
            String ma = request.getParameter("ma");
            if (ma != null && !ma.trim().isEmpty()) {
                sp.setMa(ma.trim());
            }
            sp.setTen(request.getParameter("ten"));
            sp.setMoTa(request.getParameter("moTa"));

            String trangThaiStr = request.getParameter("trangThai");
            if (trangThaiStr != null && !trangThaiStr.trim().isEmpty()) {
                sp.setTrangThai(Boolean.parseBoolean(trangThaiStr));
            } else {
                sp.setTrangThai(true);
            }
            sp.setNgayTao(new java.util.Date());

            String dId = request.getParameter("danhMucId");
            String tId = request.getParameter("thuongHieuId");
            String cId = request.getParameter("chatLieuId");
            String lgId = request.getParameter("loaiGongId");

            if (dId != null && !dId.isEmpty()) sp.setDanhMuc(danhMucRepo.getOne(Integer.parseInt(dId)));
            if (tId != null && !tId.isEmpty()) sp.setThuongHieu(thuongHieuRepo.getOne(Integer.parseInt(tId)));
            if (cId != null && !cId.isEmpty()) sp.setChatLieu(chatLieuRepo.getOne(Integer.parseInt(cId)));
            if (lgId != null && !lgId.isEmpty()) sp.setLoaiGong(loaiGongRepo.getOne(Integer.parseInt(lgId)));

            sanPhamRepo.add(sp);

            if (sp.getId() == null) {
                System.err.println("Lỗi: Không thể lưu sản phẩm vào database");
                response.sendRedirect(request.getContextPath() + "/san-pham/hien-thi");
                return;
            }

            int soLuong = parseIntSafe(request.getParameter("soLuong"), 10);
            BigDecimal giaBan = parseDecimalSafe(request.getParameter("giaBan"));

            String[] variantMauSacIds = request.getParameterValues("variantMauSacId[]");
            String[] variantKichThuocIds = request.getParameterValues("variantKichThuocId[]");
            String[] variantSoLuongs = request.getParameterValues("variantSoLuong[]");
            String[] variantGiaBans = request.getParameterValues("variantGiaBan[]");

            // map: mauSacId -> danh sách SanPhamChiTiet vừa tạo có màu đó (để gắn ảnh sau)
            Map<String, List<SanPhamChiTiet>> spctTheoMau = new HashMap<>();

            if (variantMauSacIds != null && variantMauSacIds.length > 0) {
                for (int i = 0; i < variantMauSacIds.length; i++) {
                    SanPhamChiTiet spct = new SanPhamChiTiet();
                    spct.setSanPham(sp);

                    int sl = (variantSoLuongs != null && i < variantSoLuongs.length) ? parseIntSafe(variantSoLuongs[i], 10) : 10;
                    BigDecimal gb = (variantGiaBans != null && i < variantGiaBans.length) ? parseDecimalSafe(variantGiaBans[i]) : new BigDecimal("150000");

                    spct.setSoLuong(sl);
                    spct.setGiaBan(gb);
                    spct.setTrangThai(true);

                    String mauId = variantMauSacIds[i];
                    if (mauId != null && !mauId.isEmpty()) {
                        spct.setMauSac(mauSacRepo.getOne(Integer.parseInt(mauId)));
                    }
                    if (variantKichThuocIds != null && i < variantKichThuocIds.length && !variantKichThuocIds[i].isEmpty()) {
                        spct.setKichThuoc(kichThuocRepo.getOne(Integer.parseInt(variantKichThuocIds[i])));
                    }

                    spct.setSku(sp.getMa() + "-CT" + String.format("%02d", i + 1));

                    sanPhamChiTietRepo.add(spct);

                    if (mauId != null && !mauId.isEmpty()) {
                        spctTheoMau.computeIfAbsent(mauId, k -> new ArrayList<>()).add(spct);
                    }
                }
            } else {
                String msId = request.getParameter("mauSacId");
                String ktId = request.getParameter("kichThuocId");

                SanPhamChiTiet spct = new SanPhamChiTiet();
                spct.setSanPham(sp);
                spct.setSoLuong(soLuong > 0 ? soLuong : 10);
                spct.setGiaBan(giaBan.compareTo(BigDecimal.ZERO) > 0 ? giaBan : new BigDecimal("150000"));
                spct.setTrangThai(true);
                spct.setSku(sp.getMa() + "-CT01");

                if (msId != null && !msId.isEmpty()) {
                    spct.setMauSac(mauSacRepo.getOne(Integer.parseInt(msId)));
                }
                if (ktId != null && !ktId.isEmpty()) {
                    spct.setKichThuoc(kichThuocRepo.getOne(Integer.parseInt(ktId)));
                }

                sanPhamChiTietRepo.add(spct);

                if (msId != null && !msId.isEmpty()) {
                    spctTheoMau.computeIfAbsent(msId, k -> new ArrayList<>()).add(spct);
                }
            }

            // ===== Xử lý ảnh theo màu (input name = "anhMauSac_<mauSacId>") =====
            luuAnhTheoMauSac(request, spctTheoMau);

        } catch (Exception e) {
            e.printStackTrace();
        }
        response.sendRedirect(request.getContextPath() + "/san-pham/hien-thi");
    }

    private void luuAnhTheoMauSac(HttpServletRequest request,
                                  Map<String, List<SanPhamChiTiet>> spctTheoMau) throws IOException, ServletException {

        // Thư mục lưu ảnh vật lý (bên ngoài webapp để không mất khi redeploy)
        String uploadDir = getServletContext().getRealPath("/") + "images" + File.separator + "sanpham";
        File dir = new File(uploadDir);
        if (!dir.exists()) dir.mkdirs();

        for (Part part : request.getParts()) {
            String fieldName = part.getName();
            if (fieldName == null || !fieldName.startsWith("anhMauSac_")) continue;
            if (part.getSize() <= 0) continue; // không chọn file

            String mauSacId = fieldName.substring("anhMauSac_".length());
            List<SanPhamChiTiet> dsSpct = spctTheoMau.get(mauSacId);
            if (dsSpct == null || dsSpct.isEmpty()) continue;

            // Đặt tên file duy nhất, tránh trùng
            String submittedName = part.getSubmittedFileName();
            String ext = "";
            if (submittedName != null && submittedName.contains(".")) {
                ext = submittedName.substring(submittedName.lastIndexOf("."));
            }
            String fileName = "sp_" + System.currentTimeMillis() + "_" + mauSacId + ext;

            try (InputStream is = part.getInputStream()) {
                Files.copy(is, Paths.get(uploadDir, fileName), StandardCopyOption.REPLACE_EXISTING);
            }

            String duongDanLuu = "images/sanpham/" + fileName; // đường dẫn tương đối để render trong JSP

            // Gắn ảnh này cho TẤT CẢ biến thể (size) của màu đó, đánh dấu ảnh chính cho cái đầu tiên
            boolean isFirst = true;
            for (SanPhamChiTiet spct : dsSpct) {
                HinhAnhSanPham anh = new HinhAnhSanPham();
                anh.setSanPhamChiTiet(spct);
                anh.setDuongDan(duongDanLuu);
                anh.setAnhChinh(isFirst);
                hinhAnhSanPhamRepo.add(anh);
                isFirst = false;
            }
        }
    }
    // Hàm phụ trợ: parse số nguyên an toàn, trả về giá trị mặc định nếu lỗi/rỗng
    private int parseIntSafe(String value, int defaultValue) {
        try {
            if (value != null && !value.trim().isEmpty()) {
                return Integer.parseInt(value.trim());
            }
        } catch (NumberFormatException ignored) {}
        return defaultValue;
    }

    // Hàm phụ trợ: parse BigDecimal an toàn cho giá bán
    private BigDecimal parseDecimalSafe(String value) {
        try {
            if (value != null && !value.trim().isEmpty()) {
                return new BigDecimal(value.trim());
            }
        } catch (NumberFormatException ignored) {}
        return BigDecimal.ZERO;
    }
    private void xoaSanPham(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String idStr = request.getParameter("id");
        if (idStr != null && !idStr.isEmpty()) {
            sanPhamRepo.delete(Integer.parseInt(idStr));
        }
        response.sendRedirect(request.getContextPath() + "/san-pham/hien-thi");
    }


}