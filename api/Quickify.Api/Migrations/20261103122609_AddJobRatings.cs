using System;
using Microsoft.EntityFrameworkCore.Migrations;

#nullable disable

namespace Quickify.Api.Migrations
{
    /// <inheritdoc />
    public partial class AddJobRatings : Migration
    {
        /// <inheritdoc />
        protected override void Up(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.CreateTable(
                name: "JobRatings",
                columns: table => new
                {
                    Id = table.Column<Guid>(type: "uniqueidentifier", nullable: false),
                    RequestId = table.Column<Guid>(type: "uniqueidentifier", nullable: false),
                    RaterId = table.Column<string>(type: "nvarchar(128)", maxLength: 128, nullable: false),
                    RateeId = table.Column<string>(type: "nvarchar(128)", maxLength: 128, nullable: false),
                    Stars = table.Column<int>(type: "int", nullable: false),
                    Review = table.Column<string>(type: "nvarchar(500)", maxLength: 500, nullable: true),
                    CreatedAt = table.Column<DateTime>(type: "datetime2", nullable: false)
                },
                constraints: table =>
                {
                    table.PrimaryKey("PK_JobRatings", x => x.Id);
                    table.ForeignKey(
                        name: "FK_JobRatings_ServiceRequests_RequestId",
                        column: x => x.RequestId,
                        principalTable: "ServiceRequests",
                        principalColumn: "Id",
                        onDelete: ReferentialAction.Cascade);
                    table.ForeignKey(
                        name: "FK_JobRatings_Users_RateeId",
                        column: x => x.RateeId,
                        principalTable: "Users",
                        principalColumn: "Id",
                        onDelete: ReferentialAction.Restrict);
                    table.ForeignKey(
                        name: "FK_JobRatings_Users_RaterId",
                        column: x => x.RaterId,
                        principalTable: "Users",
                        principalColumn: "Id",
                        onDelete: ReferentialAction.Restrict);
                });

            migrationBuilder.CreateIndex(
                name: "IX_JobRatings_RateeId",
                table: "JobRatings",
                column: "RateeId");

            migrationBuilder.CreateIndex(
                name: "IX_JobRatings_RaterId",
                table: "JobRatings",
                column: "RaterId");

            migrationBuilder.CreateIndex(
                name: "IX_JobRatings_RequestId_RaterId",
                table: "JobRatings",
                columns: new[] { "RequestId", "RaterId" },
                unique: true);
        }

        /// <inheritdoc />
        protected override void Down(MigrationBuilder migrationBuilder)
        {
            migrationBuilder.DropTable(
                name: "JobRatings");
        }
    }
}
