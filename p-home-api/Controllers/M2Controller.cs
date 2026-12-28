using System.Data;
using Microsoft.AspNetCore.Mvc;
using Microsoft.EntityFrameworkCore;
using Microsoft.EntityFrameworkCore.Storage;
using PHome.Api.Data;
using PHome.Api.Security;

namespace PHome.Api.Controllers;

[ApiController]
[Route("api/v1")]
public sealed class M2Controller(PHomeDbContext dbContext, TenantContext tenantContext) : ControllerBase
{
    [HttpGet("buildings")]
    public async Task<IActionResult> GetBuildings(CancellationToken cancellationToken)
    {
        var connection = dbContext.Database.GetDbConnection();
        if (connection.State != ConnectionState.Open)
        {
            await connection.OpenAsync(cancellationToken);
        }

        await using var tenantCommand = connection.CreateCommand();
        tenantCommand.CommandText = "SELECT set_config('app.current_tenant_id', @tenantId, false)";
        var tenantParameter = tenantCommand.CreateParameter();
        tenantParameter.ParameterName = "tenantId";
        tenantParameter.Value = tenantContext.TenantId?.ToString();
        tenantCommand.Parameters.Add(tenantParameter);
        await tenantCommand.ExecuteScalarAsync(cancellationToken);

        await using var command = connection.CreateCommand();
        command.CommandText = """
            SELECT id, tenant_id, name, status, created_at
            FROM buildings
            ORDER BY name
            """;
        await using var reader = await command.ExecuteReaderAsync(cancellationToken);
        var buildings = new List<object>();
        while (await reader.ReadAsync(cancellationToken))
        {
            buildings.Add(new
            {
                id = reader.GetGuid(0),
                tenantId = reader.GetGuid(1),
                name = reader.GetString(2),
                status = reader.GetString(3),
                createdAt = reader.GetDateTime(4)
            });
        }
        return Ok(buildings);
    }

    [HttpGet("tenant-context")]
    public IActionResult GetTenantContext() =>
        Ok(new { tenantId = tenantContext.TenantId });
}
