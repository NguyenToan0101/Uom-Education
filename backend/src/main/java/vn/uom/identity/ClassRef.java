package vn.uom.identity;

import java.util.UUID;

public record ClassRef(UUID id, UUID schoolId, String name, int gradeLevel, String schoolYear) {}
