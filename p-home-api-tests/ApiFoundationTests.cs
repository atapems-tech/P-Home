using System.Net;
using Microsoft.AspNetCore.Hosting;
using Microsoft.AspNetCore.Mvc.Testing;
using Microsoft.Extensions.Hosting;

namespace PHome.Api.Tests;

public sealed class ApiTestFactory : WebApplicationFactory<PHome.Api.Program>
{
    protected override void ConfigureWebHost(IWebHostBuilder builder)
    {
        builder.UseContentRoot(@"D:\project's\P-Home\p-home-api");
        builder.UseEnvironment(Environments.Development);
    }
}

public sealed class ApiFoundationTests : IClassFixture<ApiTestFactory>
{
    private readonly ApiTestFactory factory;

    public ApiFoundationTests(ApiTestFactory factory)
    {
        this.factory = factory;
    }

    [Fact]
    public async Task LiveEndpointReturnsHealthy()
    {
        var client = factory.CreateClient();
        var response = await client.GetAsync("/health/live");

        Assert.Equal(HttpStatusCode.OK, response.StatusCode);
    }

    [Fact]
    public async Task ApiInfoReturnsRunningStatus()
    {
        var client = factory.CreateClient();
        var response = await client.GetAsync("/api/v1/info");
        var content = await response.Content.ReadAsStringAsync();

        Assert.Equal(HttpStatusCode.OK, response.StatusCode);
        Assert.Contains("\"status\":\"running\"", content);
    }

    [Fact]
    public async Task ReadyEndpointIsHealthyWhenDatabaseIsAvailable()
    {
        var client = factory.CreateClient();
        var response = await client.GetAsync("/health/ready");

        Assert.Equal(HttpStatusCode.OK, response.StatusCode);
    }
}
