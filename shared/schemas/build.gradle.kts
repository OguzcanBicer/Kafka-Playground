plugins {
    id("kafka-playground.avro-conventions")
}

// The avro plugin scans src/main/avro/**/*.avsc recursively.
// Schemas are organised by bounded context: order-events/, inventory-events/, etc.
