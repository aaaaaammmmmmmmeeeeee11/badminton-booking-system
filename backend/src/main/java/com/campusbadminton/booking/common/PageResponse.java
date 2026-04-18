package com.campusbadminton.booking.common;

import com.baomidou.mybatisplus.core.metadata.IPage;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class PageResponse<T> {

    private long current;
    private long size;
    private long total;
    private List<T> records;

    public static <T> PageResponse<T> from(IPage<T> page) {
        return new PageResponse<>(page.getCurrent(), page.getSize(), page.getTotal(), page.getRecords());
    }

    public static <T> PageResponse<T> fromList(long current, long size, List<T> records) {
        long safeCurrent = Math.max(current, 1L);
        long safeSize = Math.max(size, 1L);
        int fromIndex = (int) Math.min((safeCurrent - 1L) * safeSize, records.size());
        int toIndex = (int) Math.min(fromIndex + safeSize, records.size());
        return new PageResponse<>(safeCurrent, safeSize, records.size(), records.subList(fromIndex, toIndex));
    }
}
