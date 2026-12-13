package dev.novera.trainer.rediscache;

public record Product(long id, String name, long price) {
    public String encode() {
        return id + "|" + name + "|" + price;
    }

    public static Product parse(String raw) {
        String[] parts = raw.split("\\|", 3);
        return new Product(Long.parseLong(parts[0]), parts[1], Long.parseLong(parts[2]));
    }
}
