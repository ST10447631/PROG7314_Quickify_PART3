using System;
using Microsoft.EntityFrameworkCore.Migrations;

#nullable disable

#pragma warning disable CA1814 // Prefer jagged arrays over multidimensional

namespace Quickify.Api.Migrations
{
    /// <inheritdoc />
    public partial class InitialCreate : Migration
    {
        /// <inheritdoc />
        protected override void Up(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.CreateTable(
                name: "ServiceCategories",
                columns: table => new
                {
                    Id = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    Name = table.Column<string>(type: "nvarchar(60)", maxLength: 60, nullable: false),
                    IconKey = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    IsRegulated = table.Column<bool>(type: "bit", nullable: false),
                    RegulatoryBody = table.Column<string>(type: "nvarchar(60)", maxLength: 60, nullable: true),
                    IntakeQuestionsJson = table.Column<string>(type: "nvarchar(max)", nullable: false),
                    SortOrder = table.Column<int>(type: "int", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_ServiceCategories", x => x.Id);
                });

            migrationBuilder.CreateTable(
                name: "Users",
                columns: table => new
                {
                    Id = table.Column<string>(type: "nvarchar(128)", maxLength: 128, nullable: false),
                    Role = table.Column<string>(type: "nvarchar(20)", maxLength: 20, nullable: true),
                    DisplayName = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: false),
                    Email = table.Column<string>(type: "nvarchar(256)", maxLength: 256, nullable: false),
                    Phone = table.Column<string>(type: "nvarchar(20)", maxLength: 20, nullable: true),
                    Language = table.Column<string>(type: "nvarchar(5)", maxLength: 5, nullable: false),
                    MarketingNotificationsEnabled = table.Column<bool>(type: "bit", nullable: false),
                    JobAlertsEnabled = table.Column<bool>(type: "bit", nullable: false),
                    BiometricEnabled = table.Column<bool>(type: "bit", nullable: false),
                    DefaultAddressLabel = table.Column<string>(type: "nvarchar(20)", maxLength: 20, nullable: true),
                    DefaultAddress = table.Column<string>(type: "nvarchar(250)", maxLength: 250, nullable: true),
                    DefaultSuburb = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: true),
                    DefaultLatitude = table.Column<double>(type: "float", nullable: true),
                    DefaultLongitude = table.Column<double>(type: "float", nullable: true),
                    CreatedAt = table.Column<DateTime>(type: "datetime2", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_Users", x => x.Id);
                });

            migrationBuilder.CreateTable(
                name: "ProviderProfiles",
                columns: table => new
                {
                    UserId = table.Column<string>(type: "nvarchar(128)", maxLength: 128, nullable: false),
                    BusinessName = table.Column<string>(type: "nvarchar(120)", maxLength: 120, nullable: false),
                    BusinessEmail = table.Column<string>(type: "nvarchar(256)", maxLength: 256, nullable: true),
                    BaseSuburb = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: true),
                    BaseLatitude = table.Column<double>(type: "float", nullable: false),
                    BaseLongitude = table.Column<double>(type: "float", nullable: false),
                    ServiceRadiusKm = table.Column<int>(type: "int", nullable: false),
                    IsAvailable = table.Column<bool>(type: "bit", nullable: false),
                    IsVerified = table.Column<bool>(type: "bit", nullable: false),
                    Tier = table.Column<string>(type: "nvarchar(20)", maxLength: 20, nullable: false),
                    RatingMean = table.Column<decimal>(type: "decimal(3,2)", nullable: false),
                    CompletedJobCount = table.Column<int>(type: "int", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_ProviderProfiles", x => x.UserId);
                    table.ForeignKey(
                        name: "FK_ProviderProfiles_Users_UserId",
                        column: x => x.UserId,
                        principalTable: "Users",
                        principalColumn: "Id",
                        onDelete: ReferentialAction.Cascade);
                });

            migrationBuilder.CreateTable(
                name: "ServiceRequests",
                columns: table => new
                {
                    Id = table.Column<Guid>(type: "uniqueidentifier", nullable: false),
                    CustomerId = table.Column<string>(type: "nvarchar(128)", maxLength: 128, nullable: false),
                    CategoryId = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    Description = table.Column<string>(type: "nvarchar(500)", maxLength: 500, nullable: false),
                    Urgency = table.Column<string>(type: "nvarchar(20)", maxLength: 20, nullable: false),
                    Status = table.Column<string>(type: "nvarchar(20)", maxLength: 20, nullable: false),
                    Suburb = table.Column<string>(type: "nvarchar(100)", maxLength: 100, nullable: false),
                    Latitude = table.Column<double>(type: "float", nullable: false),
                    Longitude = table.Column<double>(type: "float", nullable: false),
                    PreciseAddress = table.Column<string>(type: "nvarchar(250)", maxLength: 250, nullable: false),
                    AccessNotes = table.Column<string>(type: "nvarchar(250)", maxLength: 250, nullable: true),
                    CreatedAt = table.Column<DateTime>(type: "datetime2", nullable: false),
                    ExpiresAt = table.Column<DateTime>(type: "datetime2", nullable: false),
                    AcceptedQuoteId = table.Column<Guid>(type: "uniqueidentifier", nullable: true),
                    ConfirmedCalloutTime = table.Column<DateTime>(type: "datetime2", nullable: true),
                    CompletedAt = table.Column<DateTime>(type: "datetime2", nullable: true)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_ServiceRequests", x => x.Id);
                    table.ForeignKey(
                        name: "FK_ServiceRequests_ServiceCategories_CategoryId",
                        column: x => x.CategoryId,
                        principalTable: "ServiceCategories",
                        principalColumn: "Id",
                        onDelete: ReferentialAction.Restrict);
                    table.ForeignKey(
                        name: "FK_ServiceRequests_Users_CustomerId",
                        column: x => x.CustomerId,
                        principalTable: "Users",
                        principalColumn: "Id",
                        onDelete: ReferentialAction.Restrict);
                });

            migrationBuilder.CreateTable(
                name: "ProviderCategories",
                columns: table => new
                {
                    ProviderId = table.Column<string>(type: "nvarchar(128)", nullable: false),
                    CategoryId = table.Column<string>(type: "nvarchar(50)", nullable: false),
                    Status = table.Column<string>(type: "nvarchar(30)", maxLength: 30, nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_ProviderCategories", x => new { x.ProviderId, x.CategoryId });
                    table.ForeignKey(
                        name: "FK_ProviderCategories_ProviderProfiles_ProviderId",
                        column: x => x.ProviderId,
                        principalTable: "ProviderProfiles",
                        principalColumn: "UserId",
                        onDelete: ReferentialAction.Cascade);
                    table.ForeignKey(
                        name: "FK_ProviderCategories_ServiceCategories_CategoryId",
                        column: x => x.CategoryId,
                        principalTable: "ServiceCategories",
                        principalColumn: "Id",
                        onDelete: ReferentialAction.Restrict);
                });

            migrationBuilder.CreateTable(
                name: "VerificationDocuments",
                columns: table => new
                {
                    Id = table.Column<Guid>(type: "uniqueidentifier", nullable: false),
                    ProviderId = table.Column<string>(type: "nvarchar(128)", maxLength: 128, nullable: false),
                    Type = table.Column<string>(type: "nvarchar(40)", maxLength: 40, nullable: false),
                    CategoryId = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: true),
                    FileName = table.Column<string>(type: "nvarchar(200)", maxLength: 200, nullable: false),
                    FileUrl = table.Column<string>(type: "nvarchar(500)", maxLength: 500, nullable: true),
                    Status = table.Column<string>(type: "nvarchar(20)", maxLength: 20, nullable: false),
                    ReviewNotes = table.Column<string>(type: "nvarchar(250)", maxLength: 250, nullable: true),
                    UploadedAt = table.Column<DateTime>(type: "datetime2", nullable: false),
                    ReviewedAt = table.Column<DateTime>(type: "datetime2", nullable: true),
                    ExpiresAt = table.Column<DateTime>(type: "datetime2", nullable: true)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_VerificationDocuments", x => x.Id);
                    table.ForeignKey(
                        name: "FK_VerificationDocuments_ProviderProfiles_ProviderId",
                        column: x => x.ProviderId,
                        principalTable: "ProviderProfiles",
                        principalColumn: "UserId",
                        onDelete: ReferentialAction.Cascade);
                    table.ForeignKey(
                        name: "FK_VerificationDocuments_ServiceCategories_CategoryId",
                        column: x => x.CategoryId,
                        principalTable: "ServiceCategories",
                        principalColumn: "Id",
                        onDelete: ReferentialAction.Restrict);
                });

            migrationBuilder.CreateTable(
                name: "IntakeResponses",
                columns: table => new
                {
                    Id = table.Column<int>(type: "int", nullable: false)
                        .Annotation("SqlServer:Identity", "1, 1"),
                    RequestId = table.Column<Guid>(type: "uniqueidentifier", nullable: false),
                    QuestionKey = table.Column<string>(type: "nvarchar(50)", maxLength: 50, nullable: false),
                    AnswerValue = table.Column<string>(type: "nvarchar(250)", maxLength: 250, nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_IntakeResponses", x => x.Id);
                    table.ForeignKey(
                        name: "FK_IntakeResponses_ServiceRequests_RequestId",
                        column: x => x.RequestId,
                        principalTable: "ServiceRequests",
                        principalColumn: "Id",
                        onDelete: ReferentialAction.Cascade);
                });

            migrationBuilder.CreateTable(
                name: "Quotes",
                columns: table => new
                {
                    Id = table.Column<Guid>(type: "uniqueidentifier", nullable: false),
                    RequestId = table.Column<Guid>(type: "uniqueidentifier", nullable: false),
                    ProviderId = table.Column<string>(type: "nvarchar(128)", maxLength: 128, nullable: false),
                    Amount = table.Column<decimal>(type: "decimal(10,2)", nullable: false),
                    ArrivalWindow = table.Column<string>(type: "nvarchar(20)", maxLength: 20, nullable: false),
                    Note = table.Column<string>(type: "nvarchar(500)", maxLength: 500, nullable: true),
                    DocumentUrl = table.Column<string>(type: "nvarchar(500)", maxLength: 500, nullable: true),
                    Status = table.Column<string>(type: "nvarchar(20)", maxLength: 20, nullable: false),
                    SubmittedAt = table.Column<DateTime>(type: "datetime2", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_Quotes", x => x.Id);
                    table.ForeignKey(
                        name: "FK_Quotes_ServiceRequests_RequestId",
                        column: x => x.RequestId,
                        principalTable: "ServiceRequests",
                        principalColumn: "Id",
                        onDelete: ReferentialAction.Cascade);
                    table.ForeignKey(
                        name: "FK_Quotes_Users_ProviderId",
                        column: x => x.ProviderId,
                        principalTable: "Users",
                        principalColumn: "Id",
                        onDelete: ReferentialAction.Restrict);
                });

            migrationBuilder.InsertData(
                table: "ServiceCategories",
                columns: new[] { "Id", "IconKey", "IntakeQuestionsJson", "IsRegulated", "Name", "RegulatoryBody", "SortOrder" },
                values: new object[,]
                {
                    { "aircon", "ic_aircon", "[\r\n  {\"key\":\"unit_type\",\"label\":\"What type of unit?\",\"type\":\"select\",\"options\":[\"Split aircon\",\"Fridge / freezer\",\"Cold room\",\"Other\"],\"required\":true},\r\n  {\"key\":\"not_cooling\",\"label\":\"Has it stopped cooling?\",\"type\":\"yesno\",\"required\":true},\r\n  {\"key\":\"leaking\",\"label\":\"Is it leaking water?\",\"type\":\"yesno\",\"required\":false}\r\n]", false, "Aircon & Refrigeration", null, 5 },
                    { "electrical", "ic_electrical", "[\r\n  {\"key\":\"power_out\",\"label\":\"Is the whole property without power?\",\"type\":\"yesno\",\"required\":true},\r\n  {\"key\":\"keeps_tripping\",\"label\":\"Does the DB board keep tripping?\",\"type\":\"yesno\",\"required\":true},\r\n  {\"key\":\"burning_smell\",\"label\":\"Any burning smell or sparks?\",\"type\":\"yesno\",\"required\":true}\r\n]", true, "Electrical", "ECB", 2 },
                    { "gas", "ic_gas", "[\r\n  {\"key\":\"gas_smell\",\"label\":\"Can you smell gas?\",\"type\":\"yesno\",\"required\":true},\r\n  {\"key\":\"appliance\",\"label\":\"Which appliance?\",\"type\":\"select\",\"options\":[\"Stove / hob\",\"Geyser\",\"Heater\",\"Braai\",\"Other\"],\"required\":true},\r\n  {\"key\":\"coc_needed\",\"label\":\"Do you need a Certificate of Conformity?\",\"type\":\"yesno\",\"required\":false}\r\n]", true, "Gas", "SAQCC Gas", 7 },
                    { "handyman", "ic_handyman", "[\r\n  {\"key\":\"task_type\",\"label\":\"What kind of job?\",\"type\":\"select\",\"options\":[\"Mounting / hanging\",\"Furniture assembly\",\"Door / window repair\",\"General repair\",\"Other\"],\"required\":true},\r\n  {\"key\":\"materials_supplied\",\"label\":\"Will you supply the materials?\",\"type\":\"yesno\",\"required\":false}\r\n]", false, "Handyman", null, 8 },
                    { "locksmith", "ic_locksmith", "[\r\n  {\"key\":\"locked_out\",\"label\":\"Are you locked out right now?\",\"type\":\"yesno\",\"required\":true},\r\n  {\"key\":\"lock_type\",\"label\":\"What needs attention?\",\"type\":\"select\",\"options\":[\"Front door\",\"Security gate\",\"Car\",\"Safe\",\"Other\"],\"required\":true}\r\n]", false, "Locksmith", null, 3 },
                    { "painting", "ic_painting", "[\r\n  {\"key\":\"area\",\"label\":\"What needs painting?\",\"type\":\"select\",\"options\":[\"Interior room\",\"Exterior wall\",\"Roof\",\"Other\"],\"required\":true},\r\n  {\"key\":\"approx_size\",\"label\":\"Approximate size (e.g. 2 rooms, 40 m²)\",\"type\":\"text\",\"required\":false}\r\n]", false, "Painting", null, 9 },
                    { "plumbing", "ic_plumbing", "[\r\n  {\"key\":\"water_flowing\",\"label\":\"Is water actively flowing?\",\"type\":\"yesno\",\"required\":true},\r\n  {\"key\":\"mains_shut_off\",\"label\":\"Have you shut off the water mains?\",\"type\":\"yesno\",\"required\":true},\r\n  {\"key\":\"problem_area\",\"label\":\"Where is the problem?\",\"type\":\"select\",\"options\":[\"Geyser\",\"Bathroom\",\"Kitchen\",\"Outside / garden\",\"Other\"],\"required\":true}\r\n]", true, "Plumbing", "IOPSA", 1 },
                    { "security", "ic_security", "[\r\n  {\"key\":\"system_type\",\"label\":\"Which system?\",\"type\":\"select\",\"options\":[\"Alarm\",\"Electric fence\",\"Gate motor\",\"CCTV\",\"Intercom\"],\"required\":true},\r\n  {\"key\":\"false_triggering\",\"label\":\"Is it triggering falsely?\",\"type\":\"yesno\",\"required\":false}\r\n]", true, "Alarm & Security", "PSIRA", 6 },
                    { "vehicle", "ic_vehicle", "[\r\n  {\"key\":\"issue\",\"label\":\"What's wrong?\",\"type\":\"select\",\"options\":[\"Won't start / battery\",\"Flat tyre\",\"Out of fuel\",\"Keys locked inside\",\"Other\"],\"required\":true},\r\n  {\"key\":\"vehicle_location\",\"label\":\"Where is the vehicle?\",\"type\":\"select\",\"options\":[\"At home\",\"Roadside\",\"Parking lot\"],\"required\":true},\r\n  {\"key\":\"make_model\",\"label\":\"Vehicle make and model\",\"type\":\"text\",\"required\":false}\r\n]", false, "Vehicle & Roadside", null, 4 }
                });

            migrationBuilder.CreateIndex(
                name: "IX_IntakeResponses_RequestId",
                table: "IntakeResponses",
                column: "RequestId");

            migrationBuilder.CreateIndex(
                name: "IX_ProviderCategories_CategoryId",
                table: "ProviderCategories",
                column: "CategoryId");

            migrationBuilder.CreateIndex(
                name: "IX_Quotes_ProviderId",
                table: "Quotes",
                column: "ProviderId");

            migrationBuilder.CreateIndex(
                name: "IX_Quotes_RequestId_ProviderId",
                table: "Quotes",
                columns: new[] { "RequestId", "ProviderId" },
                unique: true,
                filter: "[Status] <> 'Withdrawn'");

            migrationBuilder.CreateIndex(
                name: "IX_ServiceRequests_CategoryId",
                table: "ServiceRequests",
                column: "CategoryId");

            migrationBuilder.CreateIndex(
                name: "IX_ServiceRequests_CustomerId",
                table: "ServiceRequests",
                column: "CustomerId");

            migrationBuilder.CreateIndex(
                name: "IX_ServiceRequests_Status_CategoryId",
                table: "ServiceRequests",
                columns: new[] { "Status", "CategoryId" });

            migrationBuilder.CreateIndex(
                name: "IX_Users_Email",
                table: "Users",
                column: "Email");

            migrationBuilder.CreateIndex(
                name: "IX_VerificationDocuments_CategoryId",
                table: "VerificationDocuments",
                column: "CategoryId");

            migrationBuilder.CreateIndex(
                name: "IX_VerificationDocuments_ProviderId",
                table: "VerificationDocuments",
                column: "ProviderId");
        }

        /// <inheritdoc />
        protected override void Down(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.DropTable(
                name: "IntakeResponses");

            migrationBuilder.DropTable(
                name: "ProviderCategories");

            migrationBuilder.DropTable(
                name: "Quotes");

            migrationBuilder.DropTable(
                name: "VerificationDocuments");

            migrationBuilder.DropTable(
                name: "ServiceRequests");

            migrationBuilder.DropTable(
                name: "ProviderProfiles");

            migrationBuilder.DropTable(
                name: "ServiceCategories");

            migrationBuilder.DropTable(
                name: "Users");
        }
    }
}
