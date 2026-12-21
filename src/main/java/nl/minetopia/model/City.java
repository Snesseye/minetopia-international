package nl.minetopia.model;

import java.util.UUID;

public record City(UUID world, String worldName, String name, String color, UUID mayor) {
}
