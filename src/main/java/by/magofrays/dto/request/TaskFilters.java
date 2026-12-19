package by.magofrays.dto.request;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;
import java.util.UUID;

public record TaskFilters(Boolean checked, Boolean marked, UUID issuedTo, UUID createdBy,
                          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime dueFrom,
                          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime dueTo) {
    public TaskFilters unchecked() {
        return new TaskFilters(false, marked, issuedTo, createdBy, dueFrom, dueTo);
    }
}
