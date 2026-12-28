using System.Data.Common;
using Microsoft.EntityFrameworkCore.Diagnostics;
using PHome.Api.Security;

namespace PHome.Api.Data;

public sealed class TenantConnectionInterceptor(TenantContext tenantContext) : DbConnectionInterceptor
{
    public override void ConnectionOpened(DbConnection connection, ConnectionEndEventData eventData)
    {
        SetTenant(connection);
        base.ConnectionOpened(connection, eventData);
    }

    public override async Task ConnectionOpenedAsync(
        DbConnection connection,
        ConnectionEndEventData eventData,
        CancellationToken cancellationToken = default)
    {
        if (tenantContext.TenantId is { } tenantId)
        {
            await using var command = connection.CreateCommand();
            command.CommandText = "SELECT set_config('app.current_tenant_id', @tenantId, false)";
            var parameter = command.CreateParameter();
            parameter.ParameterName = "tenantId";
            parameter.Value = tenantId.ToString();
            command.Parameters.Add(parameter);
            await command.ExecuteScalarAsync(cancellationToken);
        }
        await base.ConnectionOpenedAsync(connection, eventData, cancellationToken);
    }

    private void SetTenant(DbConnection connection)
    {
        if (tenantContext.TenantId is not { } tenantId) return;
        using var command = connection.CreateCommand();
        command.CommandText = "SELECT set_config('app.current_tenant_id', @tenantId, false)";
        var parameter = command.CreateParameter();
        parameter.ParameterName = "tenantId";
        parameter.Value = tenantId.ToString();
        command.Parameters.Add(parameter);
        command.ExecuteScalar();
    }

}
