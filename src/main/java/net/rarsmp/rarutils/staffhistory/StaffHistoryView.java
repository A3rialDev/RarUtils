package net.rarsmp.rarutils.staffhistory;

public record StaffHistoryView(StaffHistoryFilter filter, StaffHistorySort sort) {

    public static StaffHistoryView defaults() {
        return new StaffHistoryView(StaffHistoryFilter.ALL, StaffHistorySort.NEWEST);
    }

    public StaffHistoryView next() {
        StaffHistoryFilter[] filters = StaffHistoryFilter.values();
        StaffHistorySort[] sorts = StaffHistorySort.values();
        int filterIndex = filter.ordinal();
        int sortIndex = sort.ordinal() + 1;
        if (sortIndex >= sorts.length) {
            sortIndex = 0;
            filterIndex = (filterIndex + 1) % filters.length;
        }
        return new StaffHistoryView(filters[filterIndex], sorts[sortIndex]);
    }

    public String displayName() {
        if (filter == StaffHistoryFilter.ALL) {
            return sort.displayName();
        }
        return filter.displayName() + " · " + sort.displayName();
    }
}
