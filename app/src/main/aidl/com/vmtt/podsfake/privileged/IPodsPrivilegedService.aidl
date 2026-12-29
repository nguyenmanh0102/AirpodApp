package com.vmtt.podsfake.privileged;

/**
 * Dịch vụ chạy trong tiến trình đặc quyền của Shizuku (shell/root),
 * chạy lệnh cấp quyền cho chính Pods và thử đặt ưu tiên codec AAC
 * từ tiến trình đặc quyền. Kết quả exec/setAacPriority: dòng đầu là
 * mã thoát (0 = hệ thống chấp nhận), phần còn lại là thông điệp.
 */
interface IPodsPrivilegedService {
    // AIDL bắt buộc: đã gán id cho một phương thức thì phải gán cho
    // mọi phương thức. destroy giữ id 16777114 theo quy ước
    // UserService của Shizuku; exec lấy id 1, setAacPriority id 2.
    void destroy() = 16777114;
    String exec(String command) = 1;
    String setAacPriority(String mac) = 2;
}
