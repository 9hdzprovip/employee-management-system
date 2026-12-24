package com.example.Employee_management_system.service;

import com.example.Employee_management_system.entity.Employee;
import com.example.Employee_management_system.exception.BadRequestException;
import com.example.Employee_management_system.repository.PayrollMonthRepository;
import com.example.Employee_management_system.util.PayrollText;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.Supplier;

/** Chặn các thay đổi làm một tháng đã chốt ra số khác khi mở lại rồi tính lại. */
@Service
@RequiredArgsConstructor
public class ClosedMonthGuard {

    private final PayrollMonthRepository payrollMonthRepo;
    private final PayrollSettingService payrollSettings;

    /**
     * Thực hiện thay đổi trên một nhân viên, rồi từ chối nếu một tháng đã chốt mà người này có lương bị ảnh hưởng.
     *
     * @param what    tên thứ có thể bị đổi, để báo lỗi, ví dụ "các khoản phụ cấp"
     * @param valueOf giá trị dùng để tính lương của một tháng. Phải là bản sao, không phải entity đang được sửa
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public <T> T change(Long employeeId, String what, Function<String, Object> valueOf, Supplier<T> change) {
        // Người chốt lương cũng giữ khóa này, nên tháng không thể được chốt giữa lúc kiểm tra và lúc lưu
        payrollSettings.lock();
        Map<String, Object> before = new TreeMap<>();
        for (String month : payrollMonthRepo.findClosedMonthsOf(employeeId)) {
            before.put(month, valueOf.apply(month));
        }
        T result = change.get();
        before.forEach((month, value) -> {
            if (!value.equals(valueOf.apply(month))) {
                throw new BadRequestException("Thay đổi này làm khác " + what + " của tháng " + month
                        + " đã chốt lương. Hãy chọn tháng muộn hơn, hoặc nhờ quản trị viên mở lại tháng đó.");
            }
        });
        return result;
    }

    /**
     * Như {@link #change}, cho nhiều nhân viên trong một lần đổi. Người gọi phải khóa hết các nhân viên này từ trước.
     *
     * @param valuesOf giá trị của mọi người trong một tháng, theo mã nhân viên; không có gì thì không có trong kết quả
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public <T> T changeAll(Collection<Employee> employees, String what, Function<String, Map<Long, Object>> valuesOf, Supplier<T> change) {
        payrollSettings.lock();
        Map<String, List<Employee>> closed = new TreeMap<>();
        for (Employee employee : employees) {
            for (String month : payrollMonthRepo.findClosedMonthsOf(employee.getId())) {
                closed.computeIfAbsent(month, m -> new ArrayList<>()).add(employee);
            }
        }
        Map<String, Map<Long, Object>> before = new HashMap<>();
        closed.keySet().forEach(month -> before.put(month, valuesOf.apply(month)));
        T result = change.get();
        closed.forEach((month, people) -> {
            Map<Long, Object> after = valuesOf.apply(month);
            List<String> changed = people.stream()
                    .filter(e -> !Objects.equals(before.get(month).get(e.getId()), after.get(e.getId())))
                    .map(Employee::getName).toList();
            if (!changed.isEmpty()) {
                throw new BadRequestException("Thay đổi này làm khác " + what + " của tháng " + month + " đã chốt lương, với "
                        + PayrollText.names(changed) + ". Hãy chọn tháng muộn hơn, hoặc nhờ quản trị viên mở lại tháng đó.");
            }
        });
        return result;
    }
}
