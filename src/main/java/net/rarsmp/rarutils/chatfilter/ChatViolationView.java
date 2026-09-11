package net.rarsmp.rarutils.chatfilter;

public record ChatViolationView(ChatViolationFilter filter, ChatViolationSort sort) {

    public static ChatViolationView defaults() {
        return new ChatViolationView(ChatViolationFilter.ALL, ChatViolationSort.NEWEST);
    }

    public ChatViolationView next() {
        ChatViolationFilter[] filters = ChatViolationFilter.values();
        ChatViolationSort[] sorts = ChatViolationSort.values();
        int filterIndex = filter.ordinal();
        int sortIndex = sort.ordinal() + 1;
        if (sortIndex >= sorts.length) {
            sortIndex = 0;
            filterIndex = (filterIndex + 1) % filters.length;
        }
        return new ChatViolationView(filters[filterIndex], sorts[sortIndex]);
    }

    public String displayName() {
        if (filter == ChatViolationFilter.ALL) {
            return sort.displayName();
        }
        return filter.displayName() + " · " + sort.displayName();
    }
}
