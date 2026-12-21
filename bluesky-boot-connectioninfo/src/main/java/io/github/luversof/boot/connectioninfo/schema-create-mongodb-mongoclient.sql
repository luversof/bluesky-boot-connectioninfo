db.createCollection("MongoClientConnectionConfig", {
	capped: false,
		validator: {
		"$jsonSchema": {
			"bsonType": "object",
			"required": [
				"_id",
				"connectionString",
				"connection"
			],
			"properties": {
				"_id": {
					"bsonType": "objectId"
				},
				"connectionString": {
					"bsonType": "string"
				},
				"connection": {
					"bsonType": "string"
				},
				"database": {
					"bsonType": "string"
				},
				"userName": {
					"bsonType": "string"
				},
				"password": {
					"bsonType": "string"
				}
			}
		}
	}
})
