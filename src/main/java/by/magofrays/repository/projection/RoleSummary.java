package by.magofrays.repository.projection;

import java.util.List;
import java.util.UUID;

public record RoleSummary(UUID id, String name, Integer value, List<String> accesses, Integer memberCount) {
}
