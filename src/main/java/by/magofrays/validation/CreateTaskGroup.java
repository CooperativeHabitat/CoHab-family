package by.magofrays.validation;

import jakarta.validation.groups.Default;

/** Название и дедлайн обязательны при создании. При обновлении передаются только изменяемые поля. */
public interface CreateTaskGroup extends Default {
}
